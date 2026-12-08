# Enterprise Permission-Based RBAC & Multi-Tenant Isolation Plan

**Goal:** Ensure every API endpoint authorizes on **platform-defined capability permissions (`resource:action`)**, **tenant identity (`org_id`)**, and **application entitlements**, so Tenant A's admin or delegated staff can never read or mutate Tenant B's data.

---

## 1. 3-Gate Request Security Architecture

1. **Gate 1 — Cryptographic Tenant Binding (`TenantContextFilter`):**
   - Extracts `org_id` from the HMAC-SHA256 signed JWT (ignoring `X-Tenant-ID` / `orgId` params for non-superadmins).
   - Verifies `Membership` is `ACTIVE` in that `org_id` (rejects `REJECTED`/missing with `403`; forces `SUSPENDED` into read-only).
2. **Gate 2 — Module Entitlement (`@RequiresApplication("<code>")`):**
   - Verifies the target application (`STUDENT_MANAGEMENT`, `ATTENDANCE`, `FEES_FINANCE`, etc.) is enabled in `Organization.enabledApplications`.
3. **Gate 3 — Permission-Based Authorization (`@PreAuthorize("@perm.has('<resource>:<action>')")`):**
   - Evaluates caller's effective permissions for `(userId, orgId)` = `Direct Roles ∪ Group-Inherited Roles` → `RolePermissions`.
   - `SCHOOL_ADMIN` / `ADMIN` / `HEAD_MASTER` hold full tenant admin authority; any `STAFF` member granted `rbac:manage` via a custom role/group can also administer IAM **strictly within their own `org_id`**.

---

## 2. API-by-API Audit & Protection Matrix

| Controller / API Group | Tenant Isolation | Authorization Guard | Status |
|---|---|---|---|
| **IAM (`RbacController` `/api/v1/iam/**`)** | `resolveEffectiveOrgId()` enforces JWT `org_id` + `findByIdAndOrganizationId` on all path IDs | `@PreAuthorize("@perm.has('rbac:manage')")` | **Enforced** |
| **Platform Control (`PlatformAdminController`)** | Global platform scope (public slug endpoint stripped to `PublicOrganizationResponse`) | `@PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', ...)")` | **Enforced** |
| **Platform Operators (`PlatformOperatorController`)** | Global platform scope | `@PreAuthorize("hasRole('PLATFORM_SUPER_ADMIN')")` | **Enforced** |
| **Auth (`AuthController` `/api/v1/auth/**`)** | Scoped to authenticated user & active `Membership` | Public login/OTP + `PLATFORM` gateway role guard | **Enforced** |
| **Upcoming Tenant Apps (`Student`, `Attendance`, `Fees`, etc.)** | `TenantScopedEntity` (`organization_id` NOT NULL) + scoped queries | `@RequiresApplication(...)` + `@PreAuthorize("@perm.has('...')")` | **Ready (Base Guardrails)** |

---

## 3. Caching & Cache Eviction (20k–30k Users Scale)
- `RbacAuthorizationService` caches effective permissions per `userId:orgId` for **30 seconds**.
- Any mutation in `RbacServiceImpl` (`assignRolesToMember`, `assignGroupsToMember`, `assignRolesToGroup`, `updateCustomRole`, `updateMembershipStatus`, `approveStaffMembership`, `rejectStaffMembership`) calls `evictOrg(orgId)` so permission revocations take effect immediately.
