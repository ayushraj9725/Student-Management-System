# 02. Application Entitlement & Feature Flag Security Gaps

**Scope:** `ApplicationEntitlementServiceImpl.java`, `ApplicationEntitlementController.java`, `RbacServiceImpl.java`.  
**Status:** **FIXED** (All 11 gaps and 2 additional checks resolved and verified via `21/21 PASSED` unit & integration tests).

---

## 1. Critical Authorization Gaps (All FIXED)

| # | Gap | Why It Is Risky | Implemented Fix | Status |
|---|---|---|---|---|
| **1** | **Missing membership still gets role access** | `user.getRole()` is added even if `Membership` is missing/inactive. | Require `Membership` with `MembershipStatus.ACTIVE`; otherwise deny all tenant apps. | **FIXED** |
| **2** | **Role-name matching bypasses permissions** | `checkModuleEntitlement` checks `"TEACHER"`, `"FACULTY"`, `"ACCOUNT"`, etc. | Removed all role-name keyword matching; checks `effectivePermissions` only. | **FIXED** |
| **3** | **Default `STUDENT_MANAGEMENT` access** | Returns `true` for `STUDENT_MANAGEMENT` even with zero permissions. | Removed default-allow; default denies if permission is missing. | **FIXED** |
| **4** | **RBAC failure falls back to role matching** | `catch (Exception)` logs warning and continues to role fallback. | Fails closed (denies access) if RBAC permission loading fails. | **FIXED** |

---

## 2. High-Priority Tenant & Security Gaps

| # | Gap | Why It Is Risky | Implemented Fix | Status |
|---|---|---|---|---|
| **5** | **`memberships.get(0)` fallback & inactive membership** | Falls back to first membership if `orgId` missing; doesn't check `ACTIVE`. | Requires explicit `orgId` / `TenantContextHolder` + `MembershipStatus.ACTIVE`. | **FIXED** |
| **6** | **Super Admin username check** | `"superadmin".equalsIgnoreCase(user.getUsername())` grants Super Admin. | Checks `isSuperAdmin == true` or `PLATFORM_SUPER_ADMIN` role only. | **FIXED** |
| **7** | **`isSchoolAdmin` & `rbac:manage` auto-grant all apps** | `rbac:manage` grants Finance/Exams/Attendance automatically. | Keeps `rbac:manage` scoped to IAM; relies on `effectivePermissions` for modules. | **FIXED** |
| **8** | **Missing `module.isAvailable()` check** | Doesn't check global `module.isAvailable()`. | Enforces `module.isAvailable() && schoolEnabledApps.contains(module.getCode())`. | **FIXED** |

---

## 3. Cache & Fail-Closed Gaps

| # | Gap | Why It Is Risky | Implemented Fix | Status |
|---|---|---|---|---|
| **9** | **RBAC mutations don't evict `userAuthAppsCache`** | `RbacServiceImpl` doesn't call `evictOrgFlagsCache(orgId)` after role/member updates. | Calls `applicationEntitlementService.evictOrgFlagsCache(orgId)` in `RbacServiceImpl.evictOrgPermissionCache(orgId)`. | **FIXED** |
| **10** | **Stale `userAuthAppsCache` on DB failure** | Revoked user permissions could stay active during DB error. | Fails closed for user permissions (does not serve stale `userAuthAppsCache` on error). | **FIXED** |
| **11** | **`SAFE_COLD_BASELINE` fail-open** | Assumes 3 modules are enabled if DB fails on cold start. | Removed fail-open baseline; denies if tenant config cannot be resolved. | **FIXED** |

---

## 4. Additional Checks

| Check | Status |
|---|---|
| **Invalid `orgSlug` falls back to `TenantContextHolder` / `memberships.get(0)`** | **FIXED** (Denies if non-empty `orgSlug` is not found) |
| **Anonymous authentication check (`AnonymousAuthenticationToken`)** | **FIXED** (Rejects `AnonymousAuthenticationToken` explicitly) |
| **Arbitrary `userId` over HTTP** | **ALREADY SAFE** (`ApplicationEntitlementController` uses caller from `SecurityContextHolder`) |
| **API authorization vs UI hiding** | **ALREADY ARCHITECTED** (APIs use `@RequiresApplication` + `@PreAuthorize("@perm.has('...')")`) |

---

## 5. Verification

- `ApplicationEntitlementServiceTest`: **10/10 PASSED**
- `RbacControllerSecurityAndConcurrencyTest`: **4/4 PASSED**
- `RbacServiceTest`: **7/7 PASSED**
- **Total:** **21/21 PASSED** (0 failures, 0 errors, 0 skipped)
