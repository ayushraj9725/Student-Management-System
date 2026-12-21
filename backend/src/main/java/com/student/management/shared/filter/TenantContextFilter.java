package com.student.management.shared.filter;

import com.student.management.exception.ApiErrorWriter;
import com.student.management.iam.entity.Membership;
import com.student.management.iam.enums.MembershipStatus;
import com.student.management.iam.repository.MembershipRepository;
import com.student.management.iam.security.jwt.JwtTokenProvider;
import com.student.management.platform.enums.OrganizationStatus;
import com.student.management.platform.repository.OrganizationRepository;
import com.student.management.platform.repository.OrganizationRepository.TenantSummary;
import com.student.management.shared.context.TenantContext;
import com.student.management.shared.context.TenantContextHolder;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Filter that intercepts incoming HTTP requests to resolve the tenant context.
 * Non-superadmin users have their tenant context cryptographically enforced from their JWT,
 * preventing cross-tenant parameter tampering or stale frontend header bleed.
 * In read-only mode for suspended organizations: Safe GET/HEAD/OPTIONS requests are allowed
 * so users can view data without issues, while mutative write/edit requests (POST/PUT/PATCH/DELETE)
 * are rejected with a clean 403 response.
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class TenantContextFilter extends OncePerRequestFilter {

    private final OrganizationRepository organizationRepository;
    private final MembershipRepository membershipRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final ApiErrorWriter errors;

    private record CachedOrg(TenantSummary org, long expiresAtMs) {}
    private final java.util.concurrent.ConcurrentHashMap<Long, CachedOrg> orgCache = new java.util.concurrent.ConcurrentHashMap<>();
    private static final long ORG_CACHE_TTL_MS = 30_000L;

    private TenantSummary resolveOrganization(Long orgId, boolean write) {
        long now = System.currentTimeMillis();
        CachedOrg cached = orgCache.get(orgId);
        if (!write && cached != null && cached.expiresAtMs() > now) {
            return cached.org();
        }
        TenantSummary org = organizationRepository.findTenantSummary(orgId).orElse(null);
        if (org != null) {
            orgCache.put(orgId, new CachedOrg(org, now + ORG_CACHE_TTL_MS));
        } else {
            orgCache.remove(orgId);
        }
        return org;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        TenantContextHolder.clear();
        try {
            try {
                if (!resolveTenant(request, response)) return;
            } catch (JwtException ex) {
                log.warn("operation=tenant_resolution outcome=rejected reason={}", ex.getClass().getSimpleName());
                errors.write(response, ApiErrorWriter.body(HttpStatus.UNAUTHORIZED, "Unauthorized",
                        "Authentication required or session expired. Please sign in."));
                return;
            } catch (RuntimeException ex) {
                errors.write(response, ApiErrorWriter.failure("tenant_resolution", ex));
                return;
            }
            filterChain.doFilter(request, response);
        } finally {
            TenantContextHolder.clear();
            MDC.remove("organizationId");
            MDC.remove("userId");
        }
    }

    private boolean resolveTenant(HttpServletRequest request, HttpServletResponse response) throws IOException {
        TenantSummary org = null;
        Long callerUserId = null;
        Long callerMembershipId = null;
        String callerRole = null;
        boolean isSuperAdmin = false;
        boolean isMemberSuspended = false;
        boolean activeMembership = false;

        // 1. Check Bearer JWT for cryptographically verified organization claim
        String bearerToken = extractJwtFromRequest(request);
        if (StringUtils.hasText(bearerToken) && jwtTokenProvider.validateToken(bearerToken)) {
            Claims claims = jwtTokenProvider.getClaims(bearerToken);
            isSuperAdmin = Boolean.TRUE.equals(claims.get("isSuperAdmin", Boolean.class));
            callerRole = claims.get("role", String.class);
            if (claims.get("userId") instanceof Number n) callerUserId = n.longValue();
            if (claims.get("membership_id") instanceof Number n) callerMembershipId = n.longValue();

            if (!isSuperAdmin && claims.get("org_id") != null) {
                Long jwtOrgId = claims.get("org_id", Long.class);
                MDC.put("organizationId", jwtOrgId.toString());
                if (callerUserId != null) MDC.put("userId", callerUserId.toString());
                org = resolveOrganization(jwtOrgId, isWriteRequest(request));
                if (org == null) {
                    log.warn("operation=tenant_resolution outcome=missing organizationId={} userId={}", jwtOrgId, callerUserId);
                    errors.write(response, ApiErrorWriter.body(HttpStatus.FORBIDDEN, "Membership Revoked",
                            "Your institutional membership is not active or has been revoked."));
                    return false;
                }
                log.debug("operation=tenant_resolution organizationId={} userId={}", jwtOrgId, callerUserId);
                if (callerUserId != null && !request.getRequestURI().startsWith("/api/v1/auth/")) {
                    Optional<Membership> membershipOpt = membershipRepository.findByUserIdAndOrganizationId(callerUserId, org.getId());
                    if (membershipOpt.isEmpty()) {
                        log.warn("operation=tenant_resolution outcome=revoked organizationId={} userId={}", jwtOrgId, callerUserId);
                        errors.write(response, ApiErrorWriter.body(HttpStatus.FORBIDDEN, "Membership Revoked",
                                "Your institutional membership in '" + org.getName() + "' is not active or has been revoked."));
                        return false;
                    }
                    Membership membership = membershipOpt.get();
                    if (MembershipStatus.REJECTED.equals(membership.getStatus())) {
                        log.warn("operation=tenant_resolution outcome=rejected organizationId={} userId={}", jwtOrgId, callerUserId);
                        errors.write(response, ApiErrorWriter.body(HttpStatus.FORBIDDEN, "Membership Rejected",
                                "Your institutional membership request in '" + org.getName() + "' was rejected."));
                        return false;
                    }
                    callerMembershipId = membership.getId();
                    activeMembership = MembershipStatus.ACTIVE.equals(membership.getStatus());
                    isMemberSuspended = MembershipStatus.SUSPENDED.equals(membership.getStatus());
                }
            }
        }

        // 2. If no JWT tenant claim (e.g. Platform SuperAdmin or unauthenticated query), fallback to headers/query params
        if (org == null) {
            String tenantHeader = request.getHeader("X-Tenant-ID");
            String tenantSlugHeader = request.getHeader("X-Tenant-Slug");
            if (tenantHeader == null || tenantHeader.isBlank()) {
                tenantHeader = tenantSlugHeader;
            }
            if (tenantHeader == null || tenantHeader.isBlank()) {
                tenantHeader = request.getParameter("tenantId");
            }
            if (tenantHeader == null || tenantHeader.isBlank()) {
                tenantHeader = request.getParameter("slug");
            }
            if (tenantHeader == null || tenantHeader.isBlank()) {
                tenantHeader = request.getParameter("orgId");
            }

            if (tenantHeader != null && !tenantHeader.isBlank()) {
                try {
                    Long tenantId = Long.parseLong(tenantHeader);
                    org = organizationRepository.findTenantSummary(tenantId).orElse(null);
                } catch (NumberFormatException ignored) {
                    org = organizationRepository.findTenantSummaryBySlug(tenantHeader).orElse(null);
                }
            }
        }

        if (org != null) {
            boolean isOrgSuspended = OrganizationStatus.SUSPENDED.equals(org.getStatus());
            boolean effectiveSuspended = isOrgSuspended || isMemberSuspended;

            TenantContext tenantContext = new TenantContext(
                    callerUserId,
                    org.getId(),
                    callerMembershipId,
                    org.getSlug(),
                    callerRole,
                    isSuperAdmin,
                    effectiveSuspended,
                    activeMembership
            );

            // Enforce read-only constraint: suspended organizations or suspended members can VIEW but not EDIT/MODIFY data
            if (effectiveSuspended && isWriteRequest(request)) {
                String reason = isOrgSuspended
                        ? "Organization '" + org.getName() + "' is suspended by platform administration."
                        : "Your institutional staff membership in '" + org.getName() + "' is suspended by school administration.";
                log.warn("operation=tenant_write outcome=denied reason={} organizationId={} userId={}",
                        isOrgSuspended ? "organization_suspended" : "membership_suspended", org.getId(), callerUserId);
                errors.write(response, ApiErrorWriter.body(HttpStatus.FORBIDDEN, "Tenant Suspended",
                        reason + " Write and edit operations are disabled in read-only mode."));
                return false;
            }
            TenantContextHolder.setContext(tenantContext);
        }

        return true;
    }

    private String extractJwtFromRequest(HttpServletRequest request) {
        String bearer = request.getHeader("Authorization");
        if (StringUtils.hasText(bearer) && bearer.startsWith("Bearer ")) {
            return bearer.substring(7);
        }
        return null;
    }

    private boolean isWriteRequest(HttpServletRequest request) {
        String method = request.getMethod();
        if ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method) || "OPTIONS".equalsIgnoreCase(method)) {
            return false;
        }

        String uri = request.getRequestURI();
        // Allow authentication endpoints (login, logout, token refresh, password recovery)
        if (uri.startsWith("/api/v1/auth/")) {
            return false;
        }
        // Allow platform administration operations (e.g. superadmin unsuspending school)
        if (uri.startsWith("/api/v1/platform/")) {
            return false;
        }

        return true;
    }
}
