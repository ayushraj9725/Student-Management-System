package com.student.management.iam.service.impl;

import com.student.management.exception.BadRequestException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.iam.dto.request.*;
import com.student.management.iam.dto.response.AuthTokenResponse;
import com.student.management.iam.dto.response.OtpVerificationResponse;
import com.student.management.iam.entity.Membership;
import com.student.management.iam.repository.MembershipRepository;
import com.student.management.iam.security.entity.RefreshToken;
import com.student.management.iam.security.jwt.JwtTokenProvider;
import com.student.management.iam.security.repository.RefreshTokenRepository;
import com.student.management.iam.service.AuthService;
import com.student.management.iam.service.OtpService;
import com.student.management.iam.user.entity.User;
import com.student.management.iam.user.repository.UserRepository;
import com.student.management.platform.entity.Organization;
import com.student.management.platform.enums.OrganizationStatus;
import com.student.management.platform.repository.OrganizationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Concrete implementation of AuthService managing credentials, token lifecycle, and secure password reset.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final PasswordEncoder passwordEncoder;
    private final OtpService otpService;
    private final MembershipRepository membershipRepository;
    private final OrganizationRepository organizationRepository;
    private final com.student.management.applications.service.ApplicationEntitlementService applicationEntitlementService;

    private record OrganizationContext(Long id, String slug, String name) {}

    private OrganizationContext resolveUserOrganization(User user, String targetOrgSlug) {
        boolean isSuperAdmin = Boolean.TRUE.equals(user.getIsSuperAdmin())
                || "PLATFORM_SUPER_ADMIN".equalsIgnoreCase(user.getRole())
                || "superadmin".equalsIgnoreCase(user.getUsername());

        if (isSuperAdmin) {
            return new OrganizationContext(null, null, null);
        }

        List<Membership> memberships = membershipRepository.findAllByUserId(user.getId());
        if (memberships.isEmpty()) {
            return new OrganizationContext(null, null, null);
        }

        if (targetOrgSlug != null && !targetOrgSlug.isBlank()) {
            Organization targetOrg = organizationRepository.findBySlug(targetOrgSlug.trim()).orElse(null);
            if (targetOrg != null) {
                boolean hasMembership = memberships.stream()
                        .anyMatch(m -> targetOrg.getId().equals(m.getOrganizationId())
                                && com.student.management.iam.enums.MembershipStatus.ACTIVE.equals(m.getStatus()));
                if (hasMembership) {
                    return new OrganizationContext(targetOrg.getId(), targetOrg.getSlug(), targetOrg.getName());
                }
            }
        }

        Membership primaryMembership = memberships.stream()
                .filter(m -> com.student.management.iam.enums.MembershipStatus.ACTIVE.equals(m.getStatus()))
                .findFirst()
                .orElse(memberships.get(0));

        Long orgId = primaryMembership.getOrganizationId();
        if (orgId != null) {
            Organization org = organizationRepository.findById(orgId).orElse(null);
            if (org != null) {
                return new OrganizationContext(org.getId(), org.getSlug(), org.getName());
            }
        }
        return new OrganizationContext(null, null, null);
    }

    private OrganizationContext resolveUserOrganization(User user) {
        return resolveUserOrganization(user, null);
    }

    @Override
    @Transactional
    public AuthTokenResponse login(LoginRequest request) {
        String cleanIdentifier = request.getUsernameOrEmail() != null ? request.getUsernameOrEmail().trim() : "";
        log.info("Authentication attempt for user identifier: {}", cleanIdentifier);

        User user = userRepository.findByUsernameOrEmail(cleanIdentifier, cleanIdentifier)
                .orElseThrow(() -> new BadRequestException("Invalid username or password."));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            log.warn("Authentication failed: invalid password for user '{}'", user.getUsername());
            throw new BadRequestException("Invalid username or password.");
        }

        // Scope Enforcement Guard: Strictly isolate Platform Operators (/platform) from School Portals (/)
        boolean isPlatformRole = Boolean.TRUE.equals(user.getIsSuperAdmin())
                || "PLATFORM_SUPER_ADMIN".equalsIgnoreCase(user.getRole())
                || "ONBOARDING_SPECIALIST".equalsIgnoreCase(user.getRole())
                || "SUPPORT_ENGINEER".equalsIgnoreCase(user.getRole())
                || "BILLING_OPERATIONS".equalsIgnoreCase(user.getRole());

        if ("PLATFORM".equalsIgnoreCase(request.getAuthScope()) && !isPlatformRole) {
            log.warn("SECURITY REJECTION: User '{}' with role '{}' attempted authentication via PLATFORM gateway",
                    user.getUsername(), user.getRole());
            throw new com.student.management.exception.ForbiddenException(
                    "Access Denied: This gateway is strictly reserved for Platform Operators. Please sign in at your institutional portal.");
        }

        if ("SCHOOL".equalsIgnoreCase(request.getAuthScope()) && isPlatformRole) {
            log.warn("SECURITY REJECTION: Platform operator '{}' with role '{}' attempted authentication via SCHOOL portal",
                    user.getUsername(), user.getRole());
            throw new com.student.management.exception.ForbiddenException(
                    "Access Denied: Platform Operators cannot enter school workspaces. Please sign in at /platform.");
        }

        OrganizationContext orgCtx = resolveUserOrganization(user);
        Map<String, Object> extraClaims = new HashMap<>();
        if (orgCtx.id() != null) {
            extraClaims.put("org_id", orgCtx.id());
        }
        if (orgCtx.slug() != null) {
            extraClaims.put("org_slug", orgCtx.slug());
        }

        String accessToken = jwtTokenProvider.generateAccessToken(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole(),
                user.getIsSuperAdmin(),
                extraClaims
        );

        String refreshTokenRaw = jwtTokenProvider.generateSecureRandomToken();
        ZonedDateTime refreshExpiry = ZonedDateTime.now().plusSeconds(jwtTokenProvider.getRefreshTokenExpirationMs() / 1000);

        RefreshToken refreshTokenEntity = RefreshToken.builder()
                .userId(user.getId())
                .tokenHash(refreshTokenRaw)
                .expiresAt(refreshExpiry)
                .build();
        refreshTokenRepository.save(refreshTokenEntity);

        log.info("User '{}' authenticated successfully. Organization context: id={}, slug={}",
                user.getUsername(), orgCtx.id(), orgCtx.slug());

        var entitlement = applicationEntitlementService.getUserEntitlements(user.getId(), orgCtx.id());
        java.util.List<String> authorizedApps = entitlement.getApplications().stream()
                .filter(a -> Boolean.TRUE.equals(a.getIsAuthorized()))
                .map(com.student.management.applications.dto.ApplicationEntitlementDto::getCode)
                .collect(java.util.stream.Collectors.toList());

        return AuthTokenResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshTokenRaw)
                .tokenType("Bearer")
                .expiresInMs(jwtTokenProvider.getAccessTokenExpirationMs())
                .userId(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .role(user.getRole())
                .isSuperAdmin(user.getIsSuperAdmin())
                .organizationId(orgCtx.id())
                .organizationSlug(orgCtx.slug())
                .organizationName(orgCtx.name())
                .authorizedApplications(authorizedApps)
                .permissions(entitlement.getEffectivePermissions())
                .build();
    }

    @Override
    @Transactional
    public AuthTokenResponse refreshToken(RefreshTokenRequest request) {
        log.info("Processing token rotation for refresh token");

        RefreshToken storedToken = refreshTokenRepository.findByTokenHash(request.getRefreshToken())
                .orElseThrow(() -> new BadRequestException("Invalid or revoked refresh token."));

        if (storedToken.isExpired()) {
            refreshTokenRepository.delete(storedToken);
            throw new BadRequestException("Refresh token has expired. Please login again.");
        }

        // Gap 1 Fix: Multi-tab race condition grace window & token reuse detection
        if (storedToken.isRevoked()) {
            if (storedToken.isWithinGracePeriod(30) && storedToken.getReplacedByToken() != null) {
                log.warn("Concurrent refresh token reuse within 30s grace window for userId={}. Reissuing access token for replaced token.", storedToken.getUserId());
                User user = userRepository.findById(storedToken.getUserId())
                        .orElseThrow(() -> new ResourceNotFoundException("User associated with refresh token not found."));

                OrganizationContext orgCtx = resolveUserOrganization(user);
                Map<String, Object> extraClaims = new HashMap<>();
                if (orgCtx.id() != null) extraClaims.put("org_id", orgCtx.id());
                if (orgCtx.slug() != null) extraClaims.put("org_slug", orgCtx.slug());

                String newAccessToken = jwtTokenProvider.generateAccessToken(
                        user.getId(),
                        user.getUsername(),
                        user.getEmail(),
                        user.getRole(),
                        user.getIsSuperAdmin(),
                        extraClaims
                );

                var entitlement = applicationEntitlementService.getUserEntitlements(user.getId(), orgCtx.id());
                java.util.List<String> authorizedApps = entitlement.getApplications().stream()
                        .filter(a -> Boolean.TRUE.equals(a.getIsAuthorized()))
                        .map(com.student.management.applications.dto.ApplicationEntitlementDto::getCode)
                        .collect(java.util.stream.Collectors.toList());

                return AuthTokenResponse.builder()
                        .accessToken(newAccessToken)
                        .refreshToken(storedToken.getReplacedByToken())
                        .tokenType("Bearer")
                        .expiresInMs(jwtTokenProvider.getAccessTokenExpirationMs())
                        .userId(user.getId())
                        .username(user.getUsername())
                        .email(user.getEmail())
                        .fullName(user.getFullName())
                        .role(user.getRole())
                        .isSuperAdmin(user.getIsSuperAdmin())
                        .organizationId(orgCtx.id())
                        .organizationSlug(orgCtx.slug())
                        .organizationName(orgCtx.name())
                        .authorizedApplications(authorizedApps)
                        .permissions(entitlement.getEffectivePermissions())
                        .build();
            } else {
                log.error("SECURITY ALERT: Compromised or expired-grace refresh token reuse detected for userId={}. Revoking all active sessions.", storedToken.getUserId());
                refreshTokenRepository.deleteAllByUserId(storedToken.getUserId());
                throw new BadRequestException("Suspicious token reuse detected. All active sessions have been revoked for your security. Please log in again.");
            }
        }

        User user = userRepository.findById(storedToken.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User associated with refresh token not found."));

        OrganizationContext orgCtx = resolveUserOrganization(user);
        Map<String, Object> extraClaims = new HashMap<>();
        if (orgCtx.id() != null) {
            extraClaims.put("org_id", orgCtx.id());
        }
        if (orgCtx.slug() != null) {
            extraClaims.put("org_slug", orgCtx.slug());
        }

        String newAccessToken = jwtTokenProvider.generateAccessToken(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole(),
                user.getIsSuperAdmin(),
                extraClaims
        );

        // 1. Issue a brand new Refresh Token
        String newRefreshTokenRaw = jwtTokenProvider.generateSecureRandomToken();
        ZonedDateTime refreshExpiry = ZonedDateTime.now().plusSeconds(jwtTokenProvider.getRefreshTokenExpirationMs() / 1000);
        RefreshToken newRefreshTokenEntity = RefreshToken.builder()
                .userId(user.getId())
                .tokenHash(newRefreshTokenRaw)
                .expiresAt(refreshExpiry)
                .isRevoked(false)
                .build();
        refreshTokenRepository.save(newRefreshTokenEntity);

        // 2. Mark old token as revoked instead of hard deleting (enables 30s grace window)
        storedToken.setRevoked(true);
        storedToken.setRevokedAt(ZonedDateTime.now());
        storedToken.setReplacedByToken(newRefreshTokenRaw);
        refreshTokenRepository.save(storedToken);

        log.info("Successfully rotated refresh token for user '{}' with organization id={}", user.getUsername(), orgCtx.id());

        var entitlement = applicationEntitlementService.getUserEntitlements(user.getId(), orgCtx.id());
        java.util.List<String> authorizedApps = entitlement.getApplications().stream()
                .filter(a -> Boolean.TRUE.equals(a.getIsAuthorized()))
                .map(com.student.management.applications.dto.ApplicationEntitlementDto::getCode)
                .collect(java.util.stream.Collectors.toList());

        return AuthTokenResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshTokenRaw)
                .tokenType("Bearer")
                .expiresInMs(jwtTokenProvider.getAccessTokenExpirationMs())
                .userId(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .role(user.getRole())
                .isSuperAdmin(user.getIsSuperAdmin())
                .organizationId(orgCtx.id())
                .organizationSlug(orgCtx.slug())
                .organizationName(orgCtx.name())
                .authorizedApplications(authorizedApps)
                .permissions(entitlement.getEffectivePermissions())
                .build();
    }

    @Override
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        String cleanEmail = request.getEmail() != null ? request.getEmail().trim().toLowerCase() : "";
        log.info("Received forgot password request for email: {}", cleanEmail);

        User user = userRepository.findByEmailIgnoreCase(cleanEmail)
                .orElseThrow(() -> new ResourceNotFoundException("No account registered with email: " + cleanEmail));

        String purpose = (request.getPurpose() != null && !request.getPurpose().isBlank())
                ? request.getPurpose().trim()
                : "FORGOT_PASSWORD";

        otpService.generateAndSendOtp(user.getEmail(), purpose);
    }

    @Override
    @Transactional
    public OtpVerificationResponse verifyOtp(VerifyOtpRequest request) {
        String cleanEmail = request.getEmail() != null ? request.getEmail().trim().toLowerCase() : "";
        String cleanOtp = request.getOtpCode() != null ? request.getOtpCode().replaceAll("\\s+", "").trim() : "";
        String purpose = (request.getPurpose() != null && !request.getPurpose().isBlank())
                ? request.getPurpose().trim()
                : "FORGOT_PASSWORD";

        log.info("Verifying OTP for password reset on email: {} with purpose: {}", cleanEmail, purpose);

        boolean isVerified = otpService.verifyOtp(cleanEmail, cleanOtp, purpose);
        if (!isVerified) {
            throw new BadRequestException("OTP verification failed.");
        }

        String resetToken = jwtTokenProvider.generatePasswordResetToken(cleanEmail);

        return OtpVerificationResponse.builder()
                .email(cleanEmail)
                .verified(true)
                .resetToken(resetToken)
                .message("OTP verified successfully. You may now reset your password.")
                .build();
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String cleanEmail = request.getEmail() != null ? request.getEmail().trim().toLowerCase() : "";
        log.info("Executing password reset for email: {}", cleanEmail);

        if (!jwtTokenProvider.validateToken(request.getResetToken())) {
            throw new BadRequestException("Invalid or expired password reset token.");
        }

        String tokenEmail = jwtTokenProvider.getUsernameFromToken(request.getResetToken());
        if (!cleanEmail.equalsIgnoreCase(tokenEmail)) {
            throw new BadRequestException("Reset token does not match the specified email address.");
        }

        User user = userRepository.findByEmailIgnoreCase(cleanEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + cleanEmail));

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        // Activate any PENDING_ACTIVATION organizations linked to this user upon password setup
        List<Membership> memberships = membershipRepository.findAllByUserId(user.getId());
        for (Membership membership : memberships) {
            organizationRepository.findById(membership.getOrganizationId()).ifPresent(org -> {
                if (org.getStatus() == OrganizationStatus.PENDING_ACTIVATION) {
                    org.setStatus(OrganizationStatus.ACTIVE);
                    organizationRepository.save(org);
                    if (applicationEntitlementService != null) {
                        applicationEntitlementService.evictOrgFlagsCache(org.getId());
                    }
                    log.info("Activated organization '{}' (id={}) upon password setup by user '{}'",
                            org.getName(), org.getId(), user.getUsername());
                }
            });
        }

        // Invalidate all active refresh tokens to force re-login across sessions
        refreshTokenRepository.deleteAllByUserId(user.getId());
        log.info("Password successfully reset for user '{}'. All active sessions invalidated.", user.getUsername());
    }

    @Override
    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokenRepository.findByTokenHash(refreshToken).ifPresent(refreshTokenRepository::delete);
            log.info("Revoked refresh token upon user logout.");
        }
    }
}
