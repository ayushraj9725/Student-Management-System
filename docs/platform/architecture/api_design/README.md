# Platform Control Plane — API Design & Request Lifecycle

This document provides the end-to-end API reference and request lifecycle for the **Platform Control Plane** (`PlatformAdminController` and `PlatformOperatorController`), tracing every endpoint from **HTTP Request → Security Guard → Business Logic → Cache / Async Side Effects → Database Operations**.

---

## 1. End-to-End Platform Request Lifecycle

```mermaid
flowchart LR
    C["Client (/platform UI)"] --> J["JwtAuthenticationFilter\n(Validate Bearer JWT & Authorities)"]
    J --> T["TenantContextFilter\n(Platform routes skip tenant lock)"]
    T --> G["@PreAuthorize Guard\n(PLATFORM_SUPER_ADMIN / Operator Roles)"]
    G --> CTRL["Controller Layer\n(PlatformAdminController /\nPlatformOperatorController)"]
    CTRL --> SVC["Service Layer (@Transactional)\n(PlatformServiceImpl /\nPlatformOperatorServiceImpl)"]
    SVC --> DB[("PostgreSQL\norganizations, subscription_plans,\nusers, memberships, otp_verifications,\nplatform_operator_invitations")]
    SVC --> CACHE["Cache Eviction\n(ApplicationEntitlementService\n.evictOrgFlagsCache)"]
    SVC --> ASYNC["Async Worker (TenantWorker)\n(EmailNotificationService\nvia Brevo / SMTP)"]
```

### Standard Error Mapping
| Exception | HTTP Status | Typical Trigger |
| :--- | :--- | :--- |
| `MethodArgumentNotValidException` | `400 Bad Request` | Bean Validation (`@Valid`) failure on DTO |
| `BadRequestException` | `400 Bad Request` | Invalid role, expired invite, resend on `SUSPENDED`/verified org |
| `AccessDeniedException` | `403 Forbidden` | Caller lacks required Platform role in `@PreAuthorize` |
| `ResourceNotFoundException` | `404 Not Found` | Organization, Plan, or Invitation ID not found |
| `DuplicateResourceException` | `409 Conflict` | Duplicate organization `slug` or duplicate School Head `email` |

---

## 2. `PlatformAdminController` (`/api/v1/platform`)

Base path: `${api.prefix:/api/v1}/platform`

### 2.1 `GET /api/v1/platform/plans`
- **Security Guard:** `@PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS')")`
- **Business Logic (`PlatformServiceImpl.getAllPlans`):**
  1. Executes inside `@Transactional(readOnly = true)`.
  2. Fetches all `SubscriptionPlan` entities and maps them via `SubscriptionPlanMapper`.
- **Database Operations:**
  - `SELECT * FROM subscription_plans`

### 2.2 `GET /api/v1/platform/organizations`
- **Security Guard:** `@PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS')")`
- **Business Logic (`PlatformServiceImpl.getAllOrganizations`):**
  1. Executes inside `@Transactional(readOnly = true)`.
  2. Loads all `SubscriptionPlan` records into an in-memory `planId → planName` map to avoid N+1 queries.
  3. Loads all `Organization` records (including `enabledApplications` collection) and maps each to `OrganizationResponse`.
- **Database Operations:**
  - `SELECT * FROM subscription_plans`
  - `SELECT * FROM organizations` + `organization_enabled_applications`

### 2.3 `GET /api/v1/platform/organizations/slug/{slug}`
- **Security Guard:** Public (permitted for login portal branding/resolution before authentication).
- **Business Logic (`PlatformServiceImpl.getOrganizationBySlug`):**
  1. Normalizes `slug` (`trim().toLowerCase()`).
  2. Looks up `Organization` by slug (throws `ResourceNotFoundException` if missing).
  3. Resolves plan name and returns minimal `PublicOrganizationResponse` (`id`, `name`, `slug`, `planName`, `status`, `enabledApplications`).
- **Database Operations:**
  - `SELECT * FROM organizations WHERE slug = ?`
  - `SELECT * FROM subscription_plans WHERE id = ?`

### 2.4 `POST /api/v1/platform/organizations`
Onboards a new school tenant, provisions its School Head account, assigns `SCHOOL_ADMIN`, and dispatches the onboarding setup OTP.
- **Security Guard:** `@PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST')")`
- **Request DTO:** `CreateOrganizationRequest` (`name`, `slug`, `planId`, `contactEmail`, optional `headEmail`, `headFullName`, `enabledApplications`)
- **Business Logic (`PlatformServiceImpl.createOrganization`):**
  1. Checks `organizationRepository.existsBySlug(request.getSlug())`; throws `DuplicateResourceException` if taken.
  2. Validates `SubscriptionPlan` exists for `request.getPlanId()`.
  3. Maps entity, sets normalized `slug`, sets `status = OrganizationStatus.PENDING_ACTIVATION`, and applies `enabledApplications` (or entity defaults).
  4. Saves `Organization`.
  5. Calls `provisionSchoolHeadAndSendInvite(saved, request)`:
     - Resolves `headEmail` (falls back to `contactEmail`) and generates a unique `username`.
     - Verifies `userRepository.existsByEmailIgnoreCase(headEmail)` is false (`DuplicateResourceException` otherwise).
     - Creates `User` (`role = "ADMIN"`, `isSuperAdmin = false`, random encoded placeholder password).
     - Creates `Membership` (`status = ACTIVE`, `approvedAt = now`).
     - Looks up template role `SCHOOL_ADMIN` (`organizationId IS NULL`) and inserts `MemberRoleMapping`.
     - Calls `otpService.generateAndSendOtp(headEmail, "ONBOARDING_SETUP")` (15-minute validity, async Brevo/SMTP email with `/setup-password` link).
  6. Returns `201 Created` with `OrganizationResponse` (including `activationOtp`).
- **Database Operations:**
  - `INSERT INTO organizations` + `organization_enabled_applications`
  - `INSERT INTO users`
  - `INSERT INTO memberships`
  - `INSERT INTO member_role_mapping`
  - `DELETE FROM otp_verifications WHERE UPPER(email) = UPPER(?)` + `INSERT INTO otp_verifications`

### 2.5 `PATCH /api/v1/platform/organizations/{id}/status`
- **Security Guard:** `@PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST')")`
- **Request DTO:** `UpdateOrganizationStatusRequest` (`status`: `PENDING_ACTIVATION`, `ACTIVE`, `SUSPENDED`, `INACTIVE`)
- **Business Logic (`PlatformServiceImpl.updateOrganizationStatus`):**
  1. Loads `Organization` by `id` (`ResourceNotFoundException` if missing).
  2. Updates `status` and persists.
- **Database Operations:**
  - `SELECT * FROM organizations WHERE id = ?`
  - `UPDATE organizations SET status = ?, updated_at = ?, updated_by = ? WHERE id = ?`

### 2.6 `POST /api/v1/platform/organizations/{id}/resend-invite`
Resends the onboarding setup email and generates a fresh 6-digit `ONBOARDING_SETUP` OTP for a pending school.
- **Security Guard:** `@PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST')")`
- **Business Logic (`PlatformServiceImpl.resendOnboardingInvite`):**
  1. Loads `Organization` by `id`.
  2. Rejects `SUSPENDED` or `INACTIVE` organizations with `BadRequestException`.
  3. Validates `contactEmail` is non-blank.
  4. If `status == ACTIVE`, checks `otpVerificationRepository.findTopByEmailIgnoreCaseAndPurposeOrderByIdDesc(targetEmail, "ONBOARDING_SETUP")`; if `isVerified == true`, throws `BadRequestException` (prevents re-inviting already-activated schools while still supporting legacy unverified `ACTIVE` tenants).
  5. Calls `otpService.generateAndSendOtp(targetEmail, "ONBOARDING_SETUP")` (invalidates prior OTPs, persists new 15-minute OTP, dispatches async email).
  6. Returns `200 OK` with `OrganizationResponse` containing the fresh `activationOtp`.
- **Database Operations:**
  - `SELECT * FROM organizations WHERE id = ?`
  - `SELECT * FROM otp_verifications WHERE UPPER(email) = UPPER(?) AND purpose = 'ONBOARDING_SETUP' ORDER BY id DESC LIMIT 1`
  - `DELETE FROM otp_verifications WHERE UPPER(email) = UPPER(?)` + `INSERT INTO otp_verifications`

### 2.7 `GET /api/v1/platform/organizations/{id}/analytics`
- **Security Guard:** `@PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS')")`
- **Business Logic (`PlatformServiceImpl.getTenantAnalytics`):**
  1. Loads `Organization` and its `SubscriptionPlan`.
  2. Counts staff memberships via `membershipRepository.countByOrganizationId(orgId)`.
  3. Returns `TenantAnalyticsResponse` with quota limits and current counts.
- **Database Operations:**
  - `SELECT * FROM organizations WHERE id = ?`
  - `SELECT * FROM subscription_plans WHERE id = ?`
  - `SELECT COUNT(*) FROM memberships WHERE organization_id = ?`

### 2.8 `PUT /api/v1/platform/organizations/{id}/applications`
- **Security Guard:** `@PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST')")`
- **Request DTO:** `UpdateOrganizationApplicationsRequest` (`enabledApplications`: `Set<String>`)
- **Business Logic (`PlatformServiceImpl.updateOrganizationApplications`):**
  1. Loads `Organization` by `id`.
  2. Replaces `enabledApplications` and saves.
  3. **Cache Eviction:** Calls `applicationEntitlementService.evictOrgFlagsCache(updated.getId())` so all tenant users immediately see the updated application flags.
- **Database Operations:**
  - `DELETE FROM organization_enabled_applications WHERE organization_id = ?` + `INSERT INTO organization_enabled_applications`

### 2.9 `GET /api/v1/platform/applications/catalog`
- **Security Guard:** `@PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS')")`
- **Business Logic (`PlatformServiceImpl.getApplicationCatalog`):**
  1. Streams `ApplicationModule.values()`, filtering out `PLATFORM_CONTROL` so only the 11 tenant-operable modules are returned.
- **Database Operations:** None (in-memory enum catalog).

---

## 3. `PlatformOperatorController` (`/api/v1/platform/operators`)

Base path: `${api.prefix:/api/v1}/platform/operators`

### 3.1 `GET /api/v1/platform/operators`
- **Security Guard:** `@PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS')")`
- **Business Logic (`PlatformOperatorServiceImpl.getAllOperators`):**
  1. Queries `userRepository.findPlatformUsers(VALID_PLATFORM_ROLES)` (`ACTIVE` operators).
  2. Queries `invitationRepository.findByStatus("INVITED")` (pending invitations).
  3. Merges and sorts: `PLATFORM_SUPER_ADMIN` first, then `ACTIVE`, then `INVITED`, then alphabetical by `fullName`.
- **Database Operations:**
  - `SELECT * FROM users WHERE role IN (...) OR is_super_admin = true`
  - `SELECT * FROM platform_operator_invitations WHERE status = 'INVITED'`

### 3.2 `POST /api/v1/platform/operators/invite`
- **Security Guard:** `@PreAuthorize("hasRole('PLATFORM_SUPER_ADMIN')")`
- **Request DTO:** `InviteOperatorRequest` (`fullName`, `email`, `role`, optional `phoneNumber`)
- **Business Logic (`PlatformOperatorServiceImpl.inviteOperator`):**
  1. Validates `role` is one of `PLATFORM_SUPER_ADMIN`, `ONBOARDING_SPECIALIST`, `SUPPORT_ENGINEER`, `BILLING_OPERATIONS`.
  2. Rejects if a `User` already exists with `email`, or an active non-expired `INVITED` invitation exists for `email`.
  3. Generates a 32-byte `SecureRandom` hex token (`rawToken`) and stores only its **SHA-256 hash** (`tokenHash`) with 48-hour `expiresAt`.
  4. Logs `[SECURITY AUDIT]` and returns `201 Created` with `OperatorResponse` (including `invitationToken`).
- **Database Operations:**
  - `SELECT ... FROM users` / `SELECT ... FROM platform_operator_invitations`
  - `INSERT INTO platform_operator_invitations`

### 3.3 `DELETE /api/v1/platform/operators/invitations/{id}`
- **Security Guard:** `@PreAuthorize("hasRole('PLATFORM_SUPER_ADMIN')")`
- **Business Logic (`PlatformOperatorServiceImpl.revokeInvitation`):**
  1. Loads invitation by `id`, verifies `status == "INVITED"`, updates `status = "REVOKED"`.
- **Database Operations:**
  - `UPDATE platform_operator_invitations SET status = 'REVOKED' WHERE id = ?`

### 3.4 `DELETE /api/v1/platform/operators/{userId}`
- **Security Guard:** `@PreAuthorize("hasRole('PLATFORM_SUPER_ADMIN')")`
- **Business Logic (`PlatformOperatorServiceImpl.removeOperator`):**
  1. Loads `User` by `userId`.
  2. Prevents deleting root `superadmin` or the caller's own account (`BadRequestException`).
  3. Deletes the `User` record and logs `[SECURITY AUDIT]`.
- **Database Operations:**
  - `DELETE FROM users WHERE id = ?`

### 3.5 `POST /api/v1/platform/operators/accept-invite`
- **Security Guard:** Public (onboarding acceptance endpoint using cryptographic invite token).
- **Request DTO:** `AcceptOperatorInviteRequest` (`token`, `password`, `confirmPassword`)
- **Business Logic (`PlatformOperatorServiceImpl.acceptInvitation`):**
  1. Verifies `password.equals(confirmPassword)`.
  2. Hashes `token` with SHA-256 and looks up `PlatformOperatorInvitation` by `tokenHash`.
  3. Verifies `status == "INVITED"` and not expired (if expired, marks `EXPIRED` and throws `BadRequestException`).
  4. Generates a unique `username` from the email prefix, encodes password, sets `isSuperAdmin = true` if `PLATFORM_SUPER_ADMIN`, and saves `User`.
  5. Updates invitation `status = "ACCEPTED"` and `acceptedAt = Instant.now()`.
- **Database Operations:**
  - `SELECT * FROM platform_operator_invitations WHERE token_hash = ?`
  - `INSERT INTO users`
  - `UPDATE platform_operator_invitations SET status = 'ACCEPTED', accepted_at = ? WHERE id = ?`

---

## 4. Platform Database Tables Summary

| Table | Primary Operations |
| :--- | :--- |
| `organizations` | Tenant provisioning (`PENDING_ACTIVATION` → `ACTIVE`), status updates, slug resolution |
| `organization_enabled_applications` | Feature-flag module assignments per tenant |
| `subscription_plans` | Quota limits (`max_students`, `max_staff`) and plan names |
| `users` | Platform operator accounts and provisioned School Head accounts |
| `memberships` | Links School Head `user_id` to `organization_id` (`ACTIVE`) |
| `member_role_mapping` | Assigns template `SCHOOL_ADMIN` role on tenant creation |
| `otp_verifications` | Stores 6-digit `ONBOARDING_SETUP` OTPs (`Instant` expiry, attempt tracking) |
| `platform_operator_invitations` | Stores SHA-256 hashed 48h platform operator invite tokens |
