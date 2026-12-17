# IAM & Application Entitlements — API Design & Request Lifecycle

This document provides the end-to-end API reference and request lifecycle for **Identity & Access Management (IAM)** and **Application Entitlements** (`AuthController`, `RbacController`, and `ApplicationEntitlementController`), tracing every endpoint from **HTTP Request → Security Filter & Guard → Business Logic → Cache / Async Side Effects → Database Operations**.

---

## 1. End-to-End IAM Request Lifecycle

```mermaid
flowchart LR
    C["Client (School Workspace / Auth)"] --> J["JwtAuthenticationFilter\n(Verify JWT & Populate SecurityContext)"]
    J --> T["TenantContextFilter\n(Resolve X-Tenant-ID / org_slug & Verify Membership)"]
    T --> G["@PreAuthorize(\"@perm.has('rbac:manage')\")\n(RbacAuthorizationService Permission Check)"]
    G --> CTRL["Controller Layer\n(AuthController / RbacController /\nApplicationEntitlementController)"]
    CTRL --> SVC["Service Layer (@Transactional)\n(AuthServiceImpl / RbacServiceImpl /\nApplicationEntitlementServiceImpl)"]
    SVC --> DB[("PostgreSQL\nusers, refresh_tokens, otp_verifications,\nmemberships, roles, permissions,\nschool_groups, mappings")]
    SVC --> CACHE["Cache Layer & Eviction\n(RbacAuthorizationService +\nApplicationEntitlementService)"]
    SVC --> ASYNC["Async Worker (TenantWorker)\n(EmailNotificationService\nvia Brevo / SMTP)"]
```

### Tenant Context & Guard Rules
- **Tenant Isolation:** `RbacController` resolves `activeOrgId` via `TenantContextHolder.getTenantId()`. Non-superadmin callers are strictly bound to their authenticated tenant context; `PLATFORM_SUPER_ADMIN` may pass `?orgId=`.
- **Fail-Closed Permission Guard:** Every RBAC endpoint requires `@PreAuthorize("@perm.has('rbac:manage')")`, evaluated dynamically against effective role + group permissions (not role names).
- **Cache Eviction:** Any mutation to roles, group-role mappings, member-group mappings, member-role mappings, or membership status calls `evictOrgPermissionCache(orgId)`, which clears both `RbacAuthorizationService.evictOrg(orgId)` and `ApplicationEntitlementService.evictOrgFlagsCache(orgId)`.

---

## 2. `AuthController` (`/api/v1/auth`)

Base path: `${api.prefix:/api/v1}/auth`

### 2.1 `POST /api/v1/auth/login`
- **Security Guard:** Public authentication endpoint.
- **Request DTO:** `LoginRequest` (`usernameOrEmail`, `password`, optional `authScope`: `"PLATFORM"` or `"SCHOOL"`)
- **Business Logic (`AuthServiceImpl.login`):**
  1. Looks up `User` by `username` or `email` (case-insensitive) and verifies BCrypt `passwordEncoder.matches(...)`.
  2. **Portal Scope Guard:**
     - `authScope == "PLATFORM"` rejects non-platform users (`ForbiddenException`).
     - `authScope == "SCHOOL"` rejects Platform Operators (`PLATFORM_SUPER_ADMIN`, `ONBOARDING_SPECIALIST`, `SUPPORT_ENGINEER`, `BILLING_OPERATIONS`) so they cannot enter school workspaces.
  3. Resolves `OrganizationContext` (`id`, `slug`, `name`) from active `Membership` (or `null` for Platform Operators).
  4. Generates signed JWT `accessToken` (with `org_id`, `org_slug` claims) and opaque `refreshToken` persisted in `refresh_tokens`.
  5. Calls `applicationEntitlementService.getUserEntitlements(user.getId(), orgCtx.id())` to return `authorizedApplications` and `permissions`.
- **Database Operations:**
  - `SELECT * FROM users WHERE LOWER(username) = LOWER(?) OR LOWER(email) = LOWER(?)`
  - `SELECT * FROM memberships WHERE user_id = ?` + `SELECT * FROM organizations WHERE id = ?`
  - `INSERT INTO refresh_tokens`

### 2.2 `POST /api/v1/auth/refresh-token`
- **Security Guard:** Public token rotation endpoint (validates opaque `refreshToken`).
- **Request DTO:** `RefreshTokenRequest` (`refreshToken`)
- **Business Logic (`AuthServiceImpl.refreshToken`):**
  1. Loads `RefreshToken` by `tokenHash`. Rejects if missing or expired (deletes expired token).
  2. **Concurrency Grace Window & Reuse Detection:**
     - If `isRevoked == true` and within **30-second grace window** with `replacedByToken != null`, reissues a fresh `accessToken` paired with `replacedByToken` (handles parallel multi-tab refresh calls).
     - If `isRevoked == true` outside the grace window, treats as compromised token reuse → **deletes all refresh tokens for `userId`** and throws `BadRequestException`.
  3. Issues a new `accessToken` + new `RefreshToken`, marks the old token `isRevoked = true` with `replacedByToken`, and returns fresh entitlements.
- **Database Operations:**
  - `SELECT * FROM refresh_tokens WHERE token_hash = ?`
  - `INSERT INTO refresh_tokens` + `UPDATE refresh_tokens SET is_revoked = true, revoked_at = ?, replaced_by_token = ?` (or `DELETE FROM refresh_tokens WHERE user_id = ?` on reuse alert)

### 2.3 `POST /api/v1/auth/forgot-password`
- **Security Guard:** Public endpoint.
- **Request DTO:** `ForgotPasswordRequest` (`email`, optional `purpose`, defaults to `"FORGOT_PASSWORD"`)
- **Business Logic (`AuthServiceImpl.forgotPassword`):**
  1. Looks up `User` by email (`ResourceNotFoundException` if not registered).
  2. Calls `otpService.generateAndSendOtp(user.getEmail(), purpose)` — deletes previous OTPs for that email, saves a 6-digit OTP (`5 min` expiry for `FORGOT_PASSWORD`, `15 min` for `ONBOARDING_SETUP`/`STAFF_INVITE`), and dispatches async email.
- **Database Operations:**
  - `SELECT * FROM users WHERE LOWER(email) = LOWER(?)`
  - `DELETE FROM otp_verifications WHERE UPPER(email) = UPPER(?)` + `INSERT INTO otp_verifications`

### 2.4 `POST /api/v1/auth/verify-otp`
- **Security Guard:** Public endpoint.
- **Request DTO:** `VerifyOtpRequest` (`email`, `otpCode`, `purpose`)
- **Business Logic (`AuthServiceImpl.verifyOtp`):**
  1. Calls `otpService.verifyOtp(cleanEmail, cleanOtp, purpose)`:
     - Fetches latest unverified `OtpVerification` for `email` + `purpose`.
     - Checks `isExpired()` (`expiresAt.isBefore(Instant.now())`).
     - Increments `attemptCount` (max `3` attempts; deletes OTP if exceeded).
     - Compares `otpCode`; on match marks `isVerified = true`.
  2. Generates short-lived `resetToken` JWT (`jwtTokenProvider.generatePasswordResetToken(cleanEmail)`).
- **Database Operations:**
  - `SELECT * FROM otp_verifications WHERE ... AND is_verified = false ORDER BY id DESC LIMIT 1`
  - `UPDATE otp_verifications SET attempt_count = ?, is_verified = ? WHERE id = ?`

### 2.5 `POST /api/v1/auth/reset-password`
- **Security Guard:** Public endpoint (validated via `resetToken` JWT).
- **Request DTO:** `ResetPasswordRequest` (`email`, `resetToken`, `newPassword`)
- **Business Logic (`AuthServiceImpl.resetPassword`):**
  1. Validates `resetToken` signature/expiry and confirms `getUsernameFromToken(resetToken)` matches `email`.
  2. Updates `User.password` with BCrypt-encoded `newPassword`.
  3. **Onboarding Auto-Activation:** Iterates over `membershipRepository.findAllByUserId(user.getId())`; for any linked `Organization` in `PENDING_ACTIVATION`, transitions `status → ACTIVE`, saves it, and evicts `applicationEntitlementService.evictOrgFlagsCache(org.getId())`.
  4. **Session Invalidation:** Deletes all `RefreshToken` rows for `user.getId()` to force clean re-login.
- **Database Operations:**
  - `UPDATE users SET password = ? WHERE id = ?`
  - `SELECT * FROM memberships WHERE user_id = ?`
  - `UPDATE organizations SET status = 'ACTIVE' WHERE id = ?` (if `PENDING_ACTIVATION`)
  - `DELETE FROM refresh_tokens WHERE user_id = ?`

### 2.6 `POST /api/v1/auth/logout`
- **Security Guard:** Public / Authenticated (`@RequestParam(required = false) String refreshToken`).
- **Business Logic (`AuthServiceImpl.logout`):**
  1. If `refreshToken` is provided, revokes/deletes that token via `refreshTokenRepository`.
- **Database Operations:**
  - `DELETE FROM refresh_tokens WHERE token_hash = ?` (when provided)

---

## 3. `RbacController` (`/api/v1/iam`)

Base path: `${api.prefix:/api/v1}/iam`. Every endpoint requires `@PreAuthorize("@perm.has('rbac:manage')")`.

| Method & Endpoint | Business Logic (`RbacServiceImpl`) | Cache Eviction | Primary DB Tables |
| :--- | :--- | :--- | :--- |
| `GET /permissions` | Returns tenant-entitled permissions (filtered by org's `enabledApplications`) when `activeOrgId` is present, else full catalog | — | `permissions`, `organizations` |
| `GET /roles` | Lists system template roles (`organizationId IS NULL`) + tenant custom roles | — | `roles`, `role_permission_mapping` |
| `POST /roles` | Creates a custom role scoped to `activeOrgId` with selected permission IDs | — | `roles`, `role_permission_mapping` |
| `PUT /roles/{roleId}` | Updates custom role name/description and replaces its permission mappings | Yes (`evictOrgPermissionCache`) | `roles`, `role_permission_mapping` |
| `GET /groups` | Lists all `SchoolGroup` departments/groups for `activeOrgId` | — | `school_groups`, `group_role_mapping` |
| `POST /groups` | Creates a `SchoolGroup` for `activeOrgId` | — | `school_groups` |
| `POST /groups/{groupId}/roles` | Assigns role IDs to a `SchoolGroup` | Yes (`evictOrgPermissionCache`) | `group_role_mapping` |
| `POST /members/{memberId}/groups` | Assigns group IDs to a `Membership` | Yes (`evictOrgPermissionCache`) | `member_group_mapping` |
| `POST /members/{memberId}/roles` | Assigns direct role IDs to a `Membership` | Yes (`evictOrgPermissionCache`) | `member_role_mapping` |
| `GET /members/{memberId}/permissions` | Computes effective roles, groups, and union of permissions for a member | — | `memberships`, `member_role_mapping`, `member_group_mapping`, `group_role_mapping`, `role_permission_mapping` |
| `GET /members` & `GET /users` | Lists tenant memberships (optionally filtered by `MembershipStatus`) with permission summaries | — | `memberships`, `users`, RBAC mappings |
| `POST /members` & `POST /users` | Provisions a new staff `User` (or links existing), creates `ACTIVE` `Membership`, assigns roles/groups, and dispatches `STAFF_INVITE` OTP (15 min) via `OtpService` | Yes (`evictOrgPermissionCache`) | `users`, `memberships`, `member_role_mapping`, `member_group_mapping`, `otp_verifications` |
| `PATCH /members/{membershipId}/status` | Updates `MembershipStatus` (`ACTIVE`, `SUSPENDED`, etc.) | Yes (`evictOrgPermissionCache`) | `memberships` |
| `POST /members/{memberId}/approve` | Approves pending staff membership, records `approvedByUserId` + `approvedAt`, optionally assigns roles/groups | Yes (`evictOrgPermissionCache`) | `memberships`, `member_role_mapping`, `member_group_mapping` |
| `POST /members/{memberId}/reject` | Rejects pending staff membership | Yes (`evictOrgPermissionCache`) | `memberships` |

---

## 4. `ApplicationEntitlementController` (`/api/v1/applications`)

Base path: `${api.prefix:/api/v1}/applications`

### 4.1 `GET /api/v1/applications/user-entitlements`
- **Security Guard:** Authenticated caller check inside `ApplicationEntitlementServiceImpl.getEntitlementsForCurrentCaller`: rejects `null` or `AnonymousAuthenticationToken` (returns empty response).
- **Query Params:** Optional `orgId`, `orgSlug`.
- **Business Logic (`ApplicationEntitlementServiceImpl`):**
  1. Resolves authenticated `User` from `SecurityContextHolder`.
  2. Resolves `targetOrgId` from `orgId`, else `orgSlug` (denies if invalid slug), else `TenantContextHolder.getTenantId()`.
  3. **Layered Entitlement Evaluation:**
     - **Platform Operator:** Returns empty tenant applications or platform-scoped view without entering school workspaces.
     - **Tenant Users:**
       1. Resolves tenant `enabledApplications` via `resolveOrgFlags(orgId)` (60s in-memory cache with per-org lock & stale-while-error resilience).
       2. Verifies `ACTIVE` `Membership` exists for `(userId, orgId)` — **fail-closed deny** if absent.
       3. Loads effective permissions via `RbacAuthorizationService` (role + group union; fail-closed on RBAC error).
       4. Evaluates each `ApplicationModule` (`COMING_SOON` blocked, tenant flag enabled, user has required permission or `SCHOOL_ADMIN` / `rbac:manage` governance as configured), caches per `(userId, orgId)` for 30s, and returns `UserApplicationEntitlementResponse`.
- **Database Operations (on cache miss):**
  - `SELECT * FROM users WHERE username = ?`
  - `SELECT * FROM organizations` + `organization_enabled_applications`
  - `SELECT * FROM memberships WHERE user_id = ? AND organization_id = ?`
  - RBAC role/group/permission join queries via `RbacAuthorizationService`
