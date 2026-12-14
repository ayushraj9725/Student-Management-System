# 01. Multi-Tenant RBAC, Feature Flags & Dynamic UI — Test Plan & On-Ground Verification Guide

**Scope:** `PermissionCatalog`, `DataInitializer`, `RbacServiceImpl`, `RbacController`, `ApplicationEntitlementServiceImpl`, `ApplicationEntitlementController`, and Frontend Guards (`workspaceNavigation.js`, `navigationConfig.ts`, `PermissionGuards.jsx`, `IamWorkspaceView.jsx`).  
**Requirements Reference:** [01_enterprise_tenant_rbac_dynamic_ui_and_guard_requirements.md](../requirements/01_enterprise_tenant_rbac_dynamic_ui_and_guard_requirements.md)  
**Architecture Reference:** [01_multi_tenant_application_rbac_architecture.md](../architecture/01_multi_tenant_application_rbac_architecture.md)

---

## 1. Automated Test Suite Inventory

### 1.1 Unit Tests
| Test Class | Test Case IDs | What It Verifies |
|---|---|---|
| `ApplicationEntitlementServiceTest` | `UT-01` .. `UT-10` | Super Admin isolation, explicit `orgId` requirement, `ACTIVE` membership enforcement, fail-closed RBAC errors, no role-name/default-student bypass, L1 cache hit, cache eviction, Stale-While-Error on warm org flags. |
| `RbacServiceTest` | `UT-11` .. `UT-19` | Staff provisioning (`INSTANT` & `EMAIL_INVITE`), approval/suspension, group-role mapping, `getPermissionsForOrganization(orgId)` filtering by school feature flags, non-existent org fail-closed, `PermissionCatalog` enrichment (`applicationCode`, `applicationTitle`, `resource`, `action`). |

### 1.2 Spring Boot Integration Tests (`@SpringBootTest` + `@ActiveProfiles("h2")` + `MockMvc` + Security Filters)
| Test Class | Test Case IDs | What It Verifies |
|---|---|---|
| `RbacControllerSecurityAndConcurrencyTest` | `IT-01` .. `IT-04` | Cross-tenant isolation (`403`), staff without `rbac:manage` blocked (`403`), concurrent role creation DB uniqueness (`201` + `409`), unauthenticated rejection. |
| `TenantRbacAndEntitlementIntegrationTest` | `IT-05` .. `IT-11` | Full HTTP + JWT + `TenantContextFilter` + H2 DB verification for:<br>• **IT-05:** `DataInitializer` idempotent sync seeds all granular permissions from `PermissionCatalog`.<br>• **IT-06:** `GET /api/v1/iam/permissions` filters strictly by School A vs. School B enabled feature flags (`School A` sees `finance:*` & not `academic:*`; `School B` sees `academic:*` & not `finance:*`).<br>• **IT-07:** **Accountant Use Case** (`CUSTOM_BURSAR` role with `finance:read`, `finance:collect`) -> `FEES_FINANCE` authorized, `STUDENT_MANAGEMENT` / `ATTENDANCE` / `IAM_GOVERNANCE` denied.<br>• **IT-08:** **Teacher Use Case** (`CLASS_FACULTY` role with `attendance:mark`, `academic:read`) -> `ATTENDANCE` & `ACADEMIC_MANAGEMENT` authorized with exact `effectivePermissions` (no `academic:update`/`academic:create`).<br>• **IT-09:** **Cross-Tenant Spoofing Prevention** -> School A user sending `X-Tenant-ID` or `?orgSlug=` for School B is denied all entitlements.<br>• **IT-10:** **Mid-Session Permission Revocation** -> Updating custom role permissions immediately evicts `orgFlagsCache` & `userAuthAppsCache` and reflects in the next HTTP call.<br>• **IT-11:** **Concurrent Multi-Tenant Entitlements** -> Parallel HTTP requests from School A Accountant and School B Teacher succeed with zero cross-tenant leakage. |

---

## 2. Running Automated Tests Locally

### 2.1 Backend Unit & Integration Tests
From the repository root in PowerShell:
```powershell
cd backend
.\mvnw.cmd test -o "-Daether.syncContext.named.factory=noop" "-DargLine=-javaagent:C:\Users\AyushRaj\.m2\repository\net\bytebuddy\byte-buddy-agent\1.18.11\byte-buddy-agent-1.18.11.jar" "-Dtest=ApplicationEntitlementServiceTest,RbacServiceTest,RbacControllerSecurityAndConcurrencyTest,TenantRbacAndEntitlementIntegrationTest"
```
**Expected Outcome:** `BUILD SUCCESS` with `0` failures, `0` errors, `0` skipped.

### 2.2 Frontend Production Build & Type Check
```powershell
cd frontend
npm run build
```
**Expected Outcome:** Compiles cleanly and generates all routes (`/`, `/[slug]/admin`, `/platform`, `/workspace`, `/setup-password`) with zero TypeScript or ESLint errors.

---

## 3. On-Ground End-to-End Verification Steps (Live Browser + API)

Start Backend (`8085`) and Frontend (`4000`), then execute these 6 on-ground checks:

### Check 1: Platform Feature Flag Configuration (Super Admin on `/platform`)
1. Log in as **Platform Super Admin** and open `/platform`.
2. Verify **School A** has `STUDENT_MANAGEMENT`, `FEES_FINANCE`, `ATTENDANCE` enabled.
3. Verify **School B** has `ATTENDANCE`, `ACADEMIC_MANAGEMENT` enabled (and `FEES_FINANCE` **disabled**).
4. Confirm Platform Super Admin **cannot** enter `/[slug]/admin` or `/workspace` for School A or School B.

### Check 2: Application-Wise & Tenant-Filtered Permission Picker (School Principal)
1. Log in as **School B's Principal** and open `/school-b/admin?tab=roles`.
2. Click **+ Create Custom Role**.
3. **Verify:**
   - Permissions are grouped **by Application Title** (e.g., *Attendance Management*, *Academic Management*, *Identity & Access (IAM)*) with `Select all` / `Clear all` per application.
   - `finance:*` permissions do **not** appear in School B's Role Builder because `FEES_FINANCE` is disabled for School B.
4. Create role `CLASS_FACULTY` with `attendance:read`, `attendance:mark`, `academic:read` (no `academic:create`/`update`/`delete`).

### Check 3: Teacher Login — Mixed Write + Read-Only View (School B)
1. Provision/assign a Teacher in School B to role `CLASS_FACULTY`.
2. Log in as that Teacher.
3. **Verify:**
   - Sidebar & App Launcher show **only** `Attendance Management` and `Academic Management` (`IAM`, `Student Management`, `Fees & Finance` are hidden).
   - Opening `Attendance` shows Roll Call actions (`attendance:mark`).
   - Opening `Academic Management` displays the `View-Only Access` badge with all Add/Edit/Delete buttons hidden (`<Can>` guard).

### Check 4: Accountant Login — Single-App Isolation (School A)
1. Log in as **School A's Principal** -> `/school-a/admin?tab=roles` -> create `SCHOOL_ACCOUNTANT` with `finance:read`, `finance:collect`.
2. Assign an Accountant user to `SCHOOL_ACCOUNTANT` and log in as the Accountant.
3. **Verify:**
   - Sidebar shows **only** `Fee Management` -> `Fee Records` and `Payment Status` (`Fee Structure` submenu is pruned because user lacks `finance:manage`).
   - Manually navigating to `/school-a/admin` or `/workspace?module=students` triggers the `403 Access Restricted` `<RouteGuard>` screen.

### Check 5: Mid-Session Permission Revocation & Immediate Cache Eviction
1. While the Teacher from Check 3 is logged in, School B's Principal removes `academic:read` from `CLASS_FACULTY` and saves.
3. **Verify:** `ACADEMIC_MANAGEMENT.isAuthorized` flips to `false` immediately without waiting for TTL expiry (via `GET /api/v1/applications/user-entitlements?orgSlug=school-b`).

### Check 6: Direct API Bypass Attempt (`403 Forbidden`)
1. Copy the School A Accountant's JWT token from Browser DevTools.
2. Call `GET http://localhost:8085/api/v1/iam/roles?orgId=1` with `Authorization: Bearer <accountant_jwt>`.
3. **Verify:** Backend returns `403 Forbidden` (proving `@PreAuthorize("@perm.has('rbac:manage')")` enforces security independently of UI hiding).
