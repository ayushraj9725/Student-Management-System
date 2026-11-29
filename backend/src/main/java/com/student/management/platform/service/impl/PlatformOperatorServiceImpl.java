package com.student.management.platform.service.impl;

import com.student.management.exception.BadRequestException;
import com.student.management.exception.ResourceNotFoundException;
import com.student.management.iam.user.entity.User;
import com.student.management.iam.user.repository.UserRepository;
import com.student.management.platform.dto.request.AcceptOperatorInviteRequest;
import com.student.management.platform.dto.request.InviteOperatorRequest;
import com.student.management.platform.dto.response.OperatorResponse;
import com.student.management.platform.entity.PlatformOperatorInvitation;
import com.student.management.platform.repository.PlatformOperatorInvitationRepository;
import com.student.management.platform.service.PlatformOperatorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformOperatorServiceImpl implements PlatformOperatorService {

    private final PlatformOperatorInvitationRepository invitationRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.frontend.url:http://localhost:4000}")
    private String frontendUrl;

    private static final Set<String> VALID_PLATFORM_ROLES = Set.of(
            "PLATFORM_SUPER_ADMIN",
            "ONBOARDING_SPECIALIST",
            "SUPPORT_ENGINEER",
            "BILLING_OPERATIONS"
    );

    @Override
    @Transactional
    public OperatorResponse inviteOperator(InviteOperatorRequest request, String inviterUsername) {
        String role = request.getRole() != null ? request.getRole().trim().toUpperCase() : "";
        if (!VALID_PLATFORM_ROLES.contains(role)) {
            throw new BadRequestException("Invalid platform role. Must be one of: " + VALID_PLATFORM_ROLES);
        }

        String email = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new BadRequestException("A registered user already exists with email: " + email);
        }

        Optional<PlatformOperatorInvitation> existingInviteOpt = invitationRepository.findByEmailIgnoreCase(email);
        if (existingInviteOpt.isPresent()) {
            PlatformOperatorInvitation existing = existingInviteOpt.get();
            if ("INVITED".equalsIgnoreCase(existing.getStatus()) && existing.getExpiresAt().isAfter(Instant.now())) {
                throw new BadRequestException("An active invitation is already pending for this email. Revoke it before re-inviting.");
            }
        }

        // Generate high-entropy 32-byte cryptographic token
        byte[] randomBytes = new byte[32];
        new SecureRandom().nextBytes(randomBytes);
        String rawToken = HexFormat.of().formatHex(randomBytes);
        String tokenHash = hashToken(rawToken);

        PlatformOperatorInvitation invitation = PlatformOperatorInvitation.builder()
                .fullName(request.getFullName().trim())
                .email(email)
                .role(role)
                .tokenHash(tokenHash)
                .status("INVITED")
                .phoneNumber(request.getPhoneNumber() != null ? request.getPhoneNumber().trim() : null)
                .expiresAt(Instant.now().plus(48, ChronoUnit.HOURS))
                .build();

        PlatformOperatorInvitation saved = invitationRepository.save(invitation);

        String activationLink = frontendUrl + "/accept-invite?token=" + rawToken;

        // Structured security audit logs & phone verification simulation
        log.info("[SECURITY AUDIT] Platform Operator invitation issued by '{}' to '{}' <{}> with role '{}'. Activation link: {}",
                inviterUsername, saved.getFullName(), saved.getEmail(), saved.getRole(), activationLink);

        if (saved.getPhoneNumber() != null && !saved.getPhoneNumber().isBlank()) {
            String simulatedOtp = rawToken.substring(0, 6).toUpperCase();
            log.info("[PHONE OTP TELEMETRY] Mock SMS to {}: Your MySchool Care Operator verification code is {}",
                    saved.getPhoneNumber(), simulatedOtp);
        }

        return OperatorResponse.builder()
                .id(saved.getId())
                .fullName(saved.getFullName())
                .email(saved.getEmail())
                .role(saved.getRole())
                .status("INVITED")
                .lastActive("Pending invite")
                .createdAt(saved.getCreatedAt() != null ? saved.getCreatedAt().toInstant() : Instant.now())
                .createdBy(saved.getCreatedBy())
                .isPendingInvite(true)
                .activationLink(activationLink)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<OperatorResponse> getAllOperators() {
        List<OperatorResponse> result = new ArrayList<>();

        // 1. Fetch active platform users
        List<User> platformUsers = userRepository.findPlatformUsers(VALID_PLATFORM_ROLES);
        for (User user : platformUsers) {
            result.add(OperatorResponse.builder()
                    .id(user.getId())
                    .fullName(user.getFullName() != null ? user.getFullName() : user.getUsername())
                    .email(user.getEmail())
                    .role(user.getRole() != null ? user.getRole() : "PLATFORM_SUPER_ADMIN")
                    .status("ACTIVE")
                    .lastActive("Just now")
                    .createdAt(user.getCreatedAt() != null ? user.getCreatedAt().toInstant() : Instant.now())
                    .createdBy(user.getCreatedBy())
                    .isPendingInvite(false)
                    .build());
        }

        // 2. Fetch pending invitations
        List<PlatformOperatorInvitation> pendingInvites = invitationRepository.findByStatus("INVITED");
        for (PlatformOperatorInvitation invite : pendingInvites) {
            result.add(OperatorResponse.builder()
                    .id(invite.getId())
                    .fullName(invite.getFullName())
                    .email(invite.getEmail())
                    .role(invite.getRole())
                    .status("INVITED")
                    .lastActive("Pending invite")
                    .createdAt(invite.getCreatedAt() != null ? invite.getCreatedAt().toInstant() : Instant.now())
                    .createdBy(invite.getCreatedBy())
                    .isPendingInvite(true)
                    .build());
        }

        // Sort: Super Admins first, then active, then invited
        result.sort((a, b) -> {
            boolean aSuper = "PLATFORM_SUPER_ADMIN".equalsIgnoreCase(a.getRole());
            boolean bSuper = "PLATFORM_SUPER_ADMIN".equalsIgnoreCase(b.getRole());
            if (aSuper != bSuper) return aSuper ? -1 : 1;
            boolean aActive = "ACTIVE".equalsIgnoreCase(a.getStatus());
            boolean bActive = "ACTIVE".equalsIgnoreCase(b.getStatus());
            if (aActive != bActive) return aActive ? -1 : 1;
            return a.getFullName().compareToIgnoreCase(b.getFullName());
        });

        return result;
    }

    @Override
    @Transactional
    public void revokeInvitation(Long invitationId) {
        PlatformOperatorInvitation invitation = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Platform operator invitation not found with ID: " + invitationId));

        if (!"INVITED".equalsIgnoreCase(invitation.getStatus())) {
            throw new BadRequestException("Invitation cannot be revoked because current status is: " + invitation.getStatus());
        }

        invitation.setStatus("REVOKED");
        invitationRepository.save(invitation);
        log.info("[SECURITY AUDIT] Platform Operator invitation #{} for '{}' was revoked", invitationId, invitation.getEmail());
    }

    @Override
    @Transactional
    public void removeOperator(Long userId, String currentUsername) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));

        if ("superadmin".equalsIgnoreCase(user.getUsername())) {
            throw new BadRequestException("Root platform superadmin cannot be removed.");
        }
        if (currentUsername != null && currentUsername.equalsIgnoreCase(user.getUsername())) {
            throw new BadRequestException("You cannot delete your own platform account.");
        }

        userRepository.delete(user);
        log.info("[SECURITY AUDIT] Platform Operator account '{}' (ID: {}) was deleted by '{}'", user.getUsername(), userId, currentUsername);
    }

    @Override
    @Transactional
    public void acceptInvitation(AcceptOperatorInviteRequest request) {
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("Passwords do not match.");
        }

        String tokenHash = hashToken(request.getToken().trim());
        PlatformOperatorInvitation invitation = invitationRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BadRequestException("Invalid or unrecognized invitation token."));

        if (!"INVITED".equalsIgnoreCase(invitation.getStatus())) {
            throw new BadRequestException("This invitation is no longer active (Status: " + invitation.getStatus() + ").");
        }

        if (invitation.getExpiresAt().isBefore(Instant.now())) {
            invitation.setStatus("EXPIRED");
            invitationRepository.save(invitation);
            throw new BadRequestException("This invitation has expired. Please request a new invitation link.");
        }

        // Generate unique username from email prefix
        String email = invitation.getEmail();
        String baseUsername = email.contains("@") ? email.substring(0, email.indexOf('@')).replaceAll("[^a-zA-Z0-9._-]", "") : email;
        String username = baseUsername;
        int counter = 1;
        while (userRepository.existsByUsername(username)) {
            username = baseUsername + counter++;
        }

        boolean isSuper = "PLATFORM_SUPER_ADMIN".equalsIgnoreCase(invitation.getRole());

        User newUser = User.builder()
                .username(username)
                .email(email)
                .password(passwordEncoder.encode(request.getPassword()))
                .fullName(invitation.getFullName())
                .role(invitation.getRole())
                .isSuperAdmin(isSuper)
                .build();

        userRepository.save(newUser);

        invitation.setStatus("ACCEPTED");
        invitation.setAcceptedAt(Instant.now());
        invitationRepository.save(invitation);

        log.info("[SECURITY AUDIT] Operator invitation accepted for '{}' <{}>. User account '{}' created with role '{}'",
                invitation.getFullName(), invitation.getEmail(), username, invitation.getRole());
    }

    private String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm unavailable", e);
        }
    }
}
