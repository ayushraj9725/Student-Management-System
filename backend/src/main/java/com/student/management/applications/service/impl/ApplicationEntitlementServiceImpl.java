package com.student.management.applications.service.impl;

import com.student.management.applications.dto.ApplicationEntitlementDto;
import com.student.management.applications.dto.UserApplicationEntitlementResponse;
import com.student.management.applications.registry.ApplicationModule;
import com.student.management.applications.service.ApplicationEntitlementService;
import com.student.management.iam.dto.response.MemberPermissionSummaryResponse;
import com.student.management.iam.entity.Membership;
import com.student.management.iam.enums.MembershipStatus;
import com.student.management.iam.repository.MembershipRepository;
import com.student.management.iam.service.RbacService;
import com.student.management.iam.user.entity.User;
import com.student.management.iam.user.repository.UserRepository;
import com.student.management.platform.entity.Organization;
import com.student.management.platform.repository.OrganizationRepository;
import com.student.management.shared.context.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

/**
 * Enterprise service evaluating strict tenant membership, platform/tenant feature flags,
 * and RBAC capability permissions to resolve operable application module entitlements.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationEntitlementServiceImpl implements ApplicationEntitlementService {

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final MembershipRepository membershipRepository;
    private final RbacService rbacService;

    private record CachedOrgFlags(
            Long id,
            String slug,
            String name,
            Set<String> enabledApplications,
            long fetchedAtMs
    ) {}

    private record CachedUserAuthApps(
            List<String> authorizedCodes,
            long fetchedAtMs
    ) {}

    private final ConcurrentHashMap<Long, CachedOrgFlags> orgFlagsCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, ReentrantLock> orgRefreshLocks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CachedUserAuthApps> userAuthAppsCache = new ConcurrentHashMap<>();

    private static final long ORG_FLAGS_TTL_MS = 60_000L;
    private static final long USER_AUTH_TTL_MS = 30_000L;
    private static final int MAX_USER_CACHE_ENTRIES = 50_000;
    private static final int MAX_ORG_LOCK_ENTRIES = 10_000;

    @Override
    public void evictOrgFlagsCache(Long orgId) {
        if (orgId == null) return;
        orgFlagsCache.remove(orgId);
        String suffix = ":" + orgId;
        userAuthAppsCache.keySet().removeIf(k -> k.endsWith(suffix));
        log.debug("Evicted L1 feature flag & entitlement cache for orgId={}", orgId);
    }

    /**
     * Test/maintenance helper to mark an org's cache entry as soft-expired without deleting stale data.
     */
    public void expireOrgFlagsCacheForTest(Long orgId) {
        if (orgId == null) return;
        orgFlagsCache.computeIfPresent(orgId, (k, old) ->
                new CachedOrgFlags(old.id(), old.slug(), old.name(), old.enabledApplications(), 0L));
    }

    @Override
    @Transactional(readOnly = true)
    public UserApplicationEntitlementResponse getUserEntitlements(Long userId, Long orgId) {
        log.debug("Resolving application entitlements for userId: {}, orgId: {}", userId, orgId);

        if (userId == null) {
            return createEmptyResponse(null);
        }

        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            log.warn("User ID {} not found. Returning empty fallback entitlements.", userId);
            return createEmptyResponse(userId);
        }

        boolean isSuperAdmin = Boolean.TRUE.equals(user.getIsSuperAdmin())
                || "PLATFORM_SUPER_ADMIN".equalsIgnoreCase(user.getRole());

        // 1. Platform Super Admin: strictly platform administration scope
        if (isSuperAdmin) {
            return buildSuperAdminResponse(user);
        }

        // 2. Require explicit tenant context (no arbitrary memberships.get(0) fallback)
        Long requestedOrgId = orgId != null ? orgId : TenantContextHolder.getTenantId();
        if (requestedOrgId == null) {
            log.warn("No explicit tenant context for userId={}. Denying tenant applications.", userId);
            return createEmptyResponse(userId);
        }

        // 3. Require ACTIVE tenant membership BEFORE proceeding
        Optional<Membership> membershipOpt = membershipRepository.findByUserIdAndOrganizationId(user.getId(), requestedOrgId);
        if (membershipOpt.isEmpty() || !MembershipStatus.ACTIVE.equals(membershipOpt.get().getStatus())) {
            log.warn("User {} has no ACTIVE membership in orgId={}. Denying all applications.", userId, requestedOrgId);
            return createEmptyResponse(userId);
        }

        // 4. Resolve Organization Feature Flags via L1 RAM Cache (Stale-While-Error on DB blip, fail-closed on cold miss)
        CachedOrgFlags orgFlags = resolveOrgFlags(requestedOrgId);
        if (orgFlags == null) {
            log.warn("Organization flags could not be resolved for orgId={}. Denying all applications.", requestedOrgId);
            return createEmptyResponse(userId);
        }

        String tenantSlug = orgFlags.slug();
        String tenantName = orgFlags.name() != null ? orgFlags.name() : "Institutional Workspace";

        // 5. Load Effective RBAC Permissions (FAIL-CLOSED if RBAC resolution throws)
        MemberPermissionSummaryResponse summary = rbacService.getMemberPermissionSummary(requestedOrgId, membershipOpt.get().getId());
        Set<String> effectivePermissions = (summary != null && summary.getEffectivePermissions() != null)
                ? summary.getEffectivePermissions()
                : Collections.emptySet();

        // 6. Evaluate School Application Modules strictly via Availability + Tenant Flag + Explicit Permission
        List<ApplicationEntitlementDto> applicationList = new ArrayList<>();
        Set<String> schoolEnabledApps = orgFlags.enabledApplications() != null
                ? orgFlags.enabledApplications()
                : Collections.emptySet();

        for (ApplicationModule module : ApplicationModule.values()) {
            if (module == ApplicationModule.PLATFORM_CONTROL) {
                continue;
            }

            boolean isSchoolEnabled = module.isAvailable() && schoolEnabledApps.contains(module.getCode());
            boolean isAuthorized = isSchoolEnabled && hasAnyRequiredPermission(module, effectivePermissions);

            String computedRoute = module.getRoute();
            if (computedRoute != null && tenantSlug != null && computedRoute.contains("{slug}")) {
                computedRoute = computedRoute.replace("{slug}", tenantSlug);
            }

            applicationList.add(ApplicationEntitlementDto.builder()
                    .id(module.getId())
                    .code(module.getCode())
                    .title(module.getTitle())
                    .description(module.getDescription())
                    .route(computedRoute)
                    .category(module.getCategory())
                    .iconColor(module.getIconColor())
                    .isAuthorized(isAuthorized)
                    .isAvailable(isSchoolEnabled)
                    .comingSoon(module.isComingSoon())
                    .requiredPermissions(module.getRequiredPermissions())
                    .build());
        }

        return UserApplicationEntitlementResponse.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .fullName(user.getFullName())
                .tenantId(requestedOrgId)
                .tenantSlug(tenantSlug)
                .tenantName(tenantName)
                .userRole(user.getRole())
                .isSuperAdmin(false)
                .effectivePermissions(effectivePermissions)
                .applications(applicationList)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public UserApplicationEntitlementResponse getUserEntitlementsBySlug(Long userId, String orgSlug) {
        if (orgSlug == null || orgSlug.isBlank()) {
            return getUserEntitlements(userId, null);
        }
        Optional<Organization> orgOpt = organizationRepository.findBySlug(orgSlug.trim());
        if (orgOpt.isEmpty()) {
            log.warn("Invalid orgSlug '{}' requested by userId={}. Denying entitlements.", orgSlug, userId);
            return createEmptyResponse(userId);
        }
        return getUserEntitlements(userId, orgOpt.get().getId());
    }

    @Override
    @Transactional(readOnly = true)
    public UserApplicationEntitlementResponse getEntitlementsForCurrentCaller(Long orgId, String orgSlug) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return createEmptyResponse(null);
        }

        String username = auth.getName();
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) {
            return createEmptyResponse(null);
        }

        Long targetOrgId = orgId;
        if (targetOrgId == null && orgSlug != null && !orgSlug.isBlank()) {
            Optional<Organization> orgOpt = organizationRepository.findBySlug(orgSlug.trim());
            if (orgOpt.isEmpty()) {
                log.warn("Invalid orgSlug '{}' requested by caller '{}'. Denying entitlements.", orgSlug, username);
                return createEmptyResponse(user.getId());
            }
            targetOrgId = orgOpt.get().getId();
        }
        if (targetOrgId == null) {
            targetOrgId = TenantContextHolder.getTenantId();
        }

        return getUserEntitlements(user.getId(), targetOrgId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> getAuthorizedApplicationCodes(Long userId, Long orgId) {
        if (userId == null || orgId == null) {
            return Collections.emptyList();
        }
        String cacheKey = userId + ":" + orgId;
        long now = System.currentTimeMillis();
        CachedUserAuthApps cached = userAuthAppsCache.get(cacheKey);
        if (cached != null && (now - cached.fetchedAtMs()) < USER_AUTH_TTL_MS) {
            return cached.authorizedCodes();
        }

        // Fail-closed for security-sensitive user permissions: do NOT serve stale userAuthAppsCache on error
        UserApplicationEntitlementResponse response = getUserEntitlements(userId, orgId);
        List<String> codes = response.getApplications().stream()
                .filter(a -> Boolean.TRUE.equals(a.getIsAuthorized()))
                .map(ApplicationEntitlementDto::getCode)
                .collect(Collectors.toList());
        if (userAuthAppsCache.size() >= MAX_USER_CACHE_ENTRIES) {
            userAuthAppsCache.entrySet().removeIf(e -> (now - e.getValue().fetchedAtMs()) >= USER_AUTH_TTL_MS);
            if (userAuthAppsCache.size() >= MAX_USER_CACHE_ENTRIES) {
                userAuthAppsCache.clear();
            }
        }
        userAuthAppsCache.put(cacheKey, new CachedUserAuthApps(List.copyOf(codes), now));
        return codes;
    }

    private boolean hasAnyRequiredPermission(ApplicationModule module, Set<String> effectivePermissions) {
        if (effectivePermissions == null || effectivePermissions.isEmpty()) {
            return false;
        }
        for (String requiredPerm : module.getRequiredPermissions()) {
            if (effectivePermissions.contains(requiredPerm)) {
                return true;
            }
        }
        return false;
    }

    private CachedOrgFlags resolveOrgFlags(Long targetOrgId) {
        if (targetOrgId == null) {
            return null;
        }

        long now = System.currentTimeMillis();
        CachedOrgFlags cached = orgFlagsCache.get(targetOrgId);
        if (cached != null && (now - cached.fetchedAtMs()) < ORG_FLAGS_TTL_MS) {
            return cached;
        }

        if (orgRefreshLocks.size() >= MAX_ORG_LOCK_ENTRIES && !orgRefreshLocks.containsKey(targetOrgId)) {
            orgRefreshLocks.entrySet().removeIf(e -> !e.getValue().isLocked() && !orgFlagsCache.containsKey(e.getKey()));
        }
        ReentrantLock lock = orgRefreshLocks.computeIfAbsent(targetOrgId, k -> new ReentrantLock());
        lock.lock();
        try {
            long innerNow = System.currentTimeMillis();
            CachedOrgFlags rechecked = orgFlagsCache.get(targetOrgId);
            if (rechecked != null && (innerNow - rechecked.fetchedAtMs()) < ORG_FLAGS_TTL_MS) {
                return rechecked;
            }

            try {
                Organization org = organizationRepository.findById(targetOrgId).orElse(null);
                if (org != null) {
                    CachedOrgFlags fresh = new CachedOrgFlags(
                            org.getId(),
                            org.getSlug(),
                            org.getName(),
                            Set.copyOf(org.getEnabledApplicationCodes()),
                            innerNow
                    );
                    orgFlagsCache.put(targetOrgId, fresh);
                    return fresh;
                }
                return rechecked;
            } catch (RuntimeException ex) {
                if (rechecked != null) {
                    log.warn("Stale-While-Error fallback: serving last known feature flags for orgId={} due to DB error: {}",
                            targetOrgId, ex.getMessage());
                    return rechecked;
                }
                log.error("Cold-start DB failure resolving flags for orgId={}: failing closed.", targetOrgId, ex);
                return null;
            }
        } finally {
            lock.unlock();
        }
    }

    private UserApplicationEntitlementResponse buildSuperAdminResponse(User user) {
        ApplicationModule platformModule = ApplicationModule.PLATFORM_CONTROL;
        ApplicationEntitlementDto dto = ApplicationEntitlementDto.builder()
                .id(platformModule.getId())
                .code(platformModule.getCode())
                .title(platformModule.getTitle())
                .description(platformModule.getDescription())
                .route(platformModule.getRoute())
                .category(platformModule.getCategory())
                .iconColor(platformModule.getIconColor())
                .isAuthorized(true)
                .isAvailable(platformModule.isAvailable())
                .comingSoon(platformModule.isComingSoon())
                .requiredPermissions(platformModule.getRequiredPermissions())
                .build();

        return UserApplicationEntitlementResponse.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .fullName(user.getFullName())
                .tenantId(null)
                .tenantSlug(null)
                .tenantName("Global Platform Administration")
                .userRole("PLATFORM_SUPER_ADMIN")
                .isSuperAdmin(true)
                .effectivePermissions(Collections.singleton("platform:super_admin"))
                .applications(Collections.singletonList(dto))
                .build();
    }

    private UserApplicationEntitlementResponse createEmptyResponse(Long userId) {
        return UserApplicationEntitlementResponse.builder()
                .userId(userId)
                .username("guest")
                .fullName("Guest")
                .tenantId(null)
                .tenantSlug(null)
                .tenantName("My School Care")
                .userRole("GUEST")
                .isSuperAdmin(false)
                .effectivePermissions(Collections.emptySet())
                .applications(Collections.emptyList())
                .build();
    }
}
