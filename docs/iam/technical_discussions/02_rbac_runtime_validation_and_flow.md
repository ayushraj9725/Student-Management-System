# RBAC Runtime Validation Flow & Ongoing Discussion Log

**Status:** Core RBAC & Multi-Tenant Isolation is **intact and enforced** across JWT authentication, `TenantContextFilter`, `@PreAuthorize("@perm.has('rbac:manage')")`, `RbacController`, and `RbacServiceImpl`.

---

## 1. End-to-End Request Flow (School Head & Delegated Staff)

```mermaid
flowchart TD
    A["1. HTTP Request + Bearer JWT"] --> B["2. TenantContextFilter (@Order 1)"]
    B -->|"Verify HMAC-SHA256 & read org_id"| C{"Active Membership?"}
    C -->|"Missing / REJECTED"| D["403 Forbidden (Revoked/Rejected)"]
    C -->|"SUSPENDED + Write Method"| E["403 Read-Only Mode"]
    C -->|"ACTIVE"| F["Set TenantContextHolder (userId, orgId, role)"]
    F --> G["3. JwtAuthenticationFilter"]
    G -->|"Load UserDetails & SecurityContext"| H["4. RbacController (@PreAuthorize @perm.has rbac:manage)"]
    H --> I{"RbacAuthorizationService (@perm)"}
    I -->|"PLATFORM_SUPER_ADMIN or SCHOOL_ADMIN/ADMIN/HEAD_MASTER"| J["Allowed (Tenant-Scoped)"]
    I -->|"STAFF user"| K["Check 30s Cache / Effective Permissions (Direct Roles U Group Roles)"]
    K -->|"Has rbac:manage"| J
    K -->|"Missing rbac:manage"| L["403 Forbidden"]
    J --> M["5. resolveEffectiveOrgId() forces JWT orgId"]
    M --> N["6. RbacServiceImpl scopes DB queries by orgId"]
    N -->|"Foreign ID / System Template edit"| O["404 Not Found / 403 Forbidden"]
    N -->|"Valid own-tenant mutation"| P["Save + Evict Org Permission Cache -> 200/201"]
```

---

## 2. Step-by-Step Validation Breakdown

1. **Login & Token Signing (`AuthServiceImpl.login`):**
   - Resolves the user's `ACTIVE` `Membership` (honoring `targetOrgSlug` if provided).
   - Embeds `userId`, `role`, `isSuperAdmin`, `org_id`, and `org_slug` into an **HMAC-SHA256 signed JWT**.
2. **Cryptographic Tenant Binding (`TenantContextFilter`):**
   - Reads `org_id` directly from the signed JWT and **ignores** any client-supplied `X-Tenant-ID` / `orgId` headers for non-superadmins.
   - Re-verifies `membershipRepository.findByUserIdAndOrganizationId(userId, orgId)` on every request (using a 30s cache for `Organization` lookup).
   - Stores `(userId, orgId, membershipId, slug, role, isSuperAdmin, suspended)` in `TenantContextHolder` (cleared in `finally`).
3. **Spring Security Identity (`JwtAuthenticationFilter`):**
   - Loads `UserDetails` and populates `SecurityContextHolder`.
4. **Permission-Based Method Guard (`RbacController` + `RbacAuthorizationService` `@perm`):**
   - Every endpoint in `RbacController` checks `@PreAuthorize("@perm.has('rbac:manage')")`.
   - `SCHOOL_ADMIN` / `ADMIN` / `HEAD_MASTER` pass immediately; regular `STAFF` users pass **only** if their `(userId, orgId)` effective permissions (cached 30s) include `rbac:manage`.
5. **Anti-IDOR & System Template Protection (`RbacController` + `RbacServiceImpl`):**
   - `resolveEffectiveOrgId(...)` forces `TenantContextHolder.getTenantId()` for all non-superadmin callers.
   - All path-ID operations (`assignRolesToGroup`, `assignGroupsToMember`, `assignRolesToMember`, `approveStaffMembership`, `rejectStaffMembership`, `updateMembershipStatus`, `updateCustomRole`) query by `organizationId` and return `404` on foreign IDs.
   - System template roles (`organizationId == null`) are immutable (`403 Forbidden` on edit).
6. **Concurrency & Cache Consistency:**
   - DB unique constraints (`uk_org_role_name`, `uk_org_group_name`, `uk_user_org`, etc.) + `GlobalExceptionHandler` (`DataIntegrityViolationException` → `409 Conflict`).
   - Every role/group/membership mutation calls `evictOrgPermissionCache(orgId)` immediately.

---

## 3. Discussion Log (Follow-ups)
- **2026-12-09 (Runtime Flow):** Documented full 6-step runtime validation flow for School Head and delegated `rbac:manage` staff.
- **2026-12-09 (Onboarding Bootstrap):** Documented the enterprise **Template Role + Atomic Onboarding Assignment** pattern:
  - Platform maintains an immutable `SCHOOL_ADMIN` system template role (`organization_id = NULL`) with all tenant permissions (including `rbac:manage`) in `role_permissions`.
  - During school onboarding (`createOrganization`), the backend atomically creates `Organization`, initial Principal `User`, `ACTIVE` `Membership`, and `MemberRoleMapping(membership_id, SCHOOL_ADMIN_role_id)`.
  - This ensures even the first School Admin's capabilities come from the DB (`MemberRoleMapping` + `RolePermission`) as a single source of truth.
- **2026-12-09 (Permission-to-Endpoint Mapping Trade-offs — Why Approach 1):**
  - **Evaluated 3 Enterprise Approaches:**
    1. **Approach 1 (`@PreAuthorize` + Versioned DB Migrations — CHOSEN):** Permissions (`resource:action`) are seeded via versioned migrations (Flyway/Liquibase, replacing `DataInitializer`), and controller methods declare `@PreAuthorize("@perm.has('...')")`.
    2. **Approach 2 (Convention-Based `@RequiresResource` + HTTP Verb):** Reduces boilerplate for pure CRUD, but custom actions (`/approve`, `/export`) still require explicit overrides.
    3. **Approach 3 (DB-Driven Route-Policy Matrix):** Allows zero-deploy remapping, but URL-pattern typos/ordering bugs can accidentally expose endpoints.
  - **Why We Chose Approach 1:** Explicit, compile-time visible right on every controller method, zero risk of URL-pattern misconfiguration, and tenants never need code changes to recombine existing permissions into custom roles.
