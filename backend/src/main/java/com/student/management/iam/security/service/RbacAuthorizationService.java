package com.student.management.iam.security.service;

import com.student.management.iam.api.PermissionChecker;
import com.student.management.iam.entity.Membership;
import com.student.management.iam.enums.MembershipStatus;
import com.student.management.iam.repository.MembershipRepository;
import com.student.management.iam.service.RbacService;
import com.student.management.iam.user.entity.User;
import com.student.management.shared.context.TenantContext;
import com.student.management.shared.context.TenantContextHolder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central permission evaluator exposed as Spring bean "perm" for @PreAuthorize("@perm.has('resource:action')").
 * Evaluates tenant-scoped effective permissions (Direct Roles U Group-Inherited Roles) with a 30s cache.
 */
@Slf4j
@Component("perm")
public class RbacAuthorizationService implements PermissionChecker {

    private final MembershipRepository membershipRepository;
    private final RbacService rbacService;

    private record CachedPermissions(Set<String> permissions, long expiresAtMs) {}
    private final ConcurrentHashMap<String, CachedPermissions> cache = new ConcurrentHashMap<>();
    private static final long CACHE_TTL_MS = 30_000L;
    private static final int MAX_USER_CACHE_ENTRIES = 50_000;

    public RbacAuthorizationService(MembershipRepository membershipRepository, @Lazy RbacService rbacService) {
        this.membershipRepository = membershipRepository;
        this.rbacService = rbacService;
    }

    @Override
    public boolean has(String permissionCode) {
        if (permissionCode == null || permissionCode.isBlank()) {
            return false;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return false;
        }

        Long userId = null;
        String role = null;
        boolean isSuperAdmin = false;

        if (auth.getPrincipal() instanceof User user) {
            userId = user.getId();
            role = user.getRole();
            isSuperAdmin = Boolean.TRUE.equals(user.getIsSuperAdmin())
                    || "PLATFORM_SUPER_ADMIN".equalsIgnoreCase(role);
        }

        if (isSuperAdmin) {
            return true;
        }

        TenantContext ctx = TenantContextHolder.getContext();
        Long orgId = ctx != null ? ctx.organizationId() : null;
        if (userId == null && ctx != null) {
            userId = ctx.userId();
        }
        if (userId == null || orgId == null) {
            return false;
        }

        Set<String> effectivePerms = getEffectivePermissionsCached(userId, orgId);
        return effectivePerms.contains(permissionCode);
    }

    public boolean hasAny(String... permissionCodes) {
        if (permissionCodes == null) return false;
        for (String code : permissionCodes) {
            if (has(code)) return true;
        }
        return false;
    }

    private Set<String> getEffectivePermissionsCached(Long userId, Long orgId) {
        String key = userId + ":" + orgId;
        long now = System.currentTimeMillis();
        CachedPermissions cached = cache.get(key);
        if (cached != null && cached.expiresAtMs() > now) {
            return cached.permissions();
        }

        Optional<Membership> membershipOpt = membershipRepository.findByUserIdAndOrganizationId(userId, orgId);
        if (membershipOpt.isEmpty() || !MembershipStatus.ACTIVE.equals(membershipOpt.get().getStatus())) {
            return Collections.emptySet();
        }

        var summary = rbacService.getMemberPermissionSummary(orgId, membershipOpt.get().getId());
        Set<String> perms = summary != null && summary.getEffectivePermissions() != null
                ? summary.getEffectivePermissions()
                : Collections.emptySet();
        if (cache.size() >= MAX_USER_CACHE_ENTRIES) {
            cache.entrySet().removeIf(e -> e.getValue().expiresAtMs() <= now);
            if (cache.size() >= MAX_USER_CACHE_ENTRIES) {
                cache.clear();
            }
        }
        cache.put(key, new CachedPermissions(perms, now + CACHE_TTL_MS));
        return perms;
    }

    public void evictOrg(Long orgId) {
        if (orgId == null) return;
        String suffix = ":" + orgId;
        cache.keySet().removeIf(k -> k.endsWith(suffix));
    }
}
