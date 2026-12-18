# Platform Gap & Bug Resolution — Onboarding Re-Invite Guard & School Admin Application Entitlements

This document records two production gaps discovered during Platform → Tenant onboarding verification, their root causes, and the implemented fixes across backend, frontend, and automated tests.

---

## Gap 1: `Resend Invite` Allowed & Visible for Already-Activated (`ACTIVE`) Schools

### Observed Behavior
- After a newly onboarded school owner completed `/setup-password` and entered their school workspace (`status = ACTIVE`), the **`Resend Invite`** button remained visible in both `SchoolsDirectoryView` and `SchoolDetailView`.
- Clicking **`Resend Invite`** on an `ACTIVE` school still succeeded whenever `otp_verifications` lacked a verified `ONBOARDING_SETUP` record (e.g., seeded schools or accounts where `OtpServiceImpl.generateAndSendOtp` cleared prior OTP rows via `deleteAllByEmailIgnoreCase`).

### Root Cause
1. **Frontend ([SchoolsDirectoryView.jsx](file:///c:/Users/AyushRaj/Desktop/Student_management_system/frontend/src/components/platform/views/SchoolsDirectoryView.jsx#L523) & [SchoolDetailView.jsx](file:///c:/Users/AyushRaj/Desktop/Student_management_system/frontend/src/components/platform/views/SchoolDetailView.jsx#L335)):** Button visibility checked `org.status !== 'SUSPENDED' && org.status !== 'INACTIVE'`, which evaluated to `true` for `ACTIVE` schools.
2. **Backend ([PlatformServiceImpl.java](file:///c:/Users/AyushRaj/Desktop/Student_management_system/backend/src/main/java/com/student/management/platform/service/impl/PlatformServiceImpl.java#L214-L234)):** `resendOnboardingInvite` allowed `ACTIVE` organizations as a fallback unless an `ONBOARDING_SETUP` OTP row was still present with `isVerified = true`.

### Resolution
- **Backend:** `PlatformServiceImpl.resendOnboardingInvite(Long id)` now strictly requires `org.getStatus() == OrganizationStatus.PENDING_ACTIVATION` and rejects `ACTIVE`, `SUSPENDED`, or `INACTIVE` organizations with `400 Bad Request` (`BadRequestException`).
- **Frontend:** Both `SchoolsDirectoryView` and `SchoolDetailView` render the **`Resend Invite`** button **only** when `isPending` (`org.status === 'PENDING_ACTIVATION' || org.status === 'PENDING'`).

---

## Gap 2: School Owner (`SCHOOL_ADMIN`) Only Received 4 of 11 Applications Despite Platform Enabling 9+ Modules

### Observed Behavior
- Platform Control saved 8–9 enabled applications for a tenant (e.g., `ADMISSIONS`, `EXAMINATIONS`, `ATTENDANCE`, `FEES_FINANCE`, `STUDENT_MANAGEMENT`, `STAFF_MANAGEMENT`, `COMMUNICATION`, `ACADEMIC_MANAGEMENT`).
- However, when the School Owner (`ADMIN` with template role `SCHOOL_ADMIN`) logged into their school workspace, the dashboard only showed **4 of 11 applications accessible**.

### Root Cause
1. In [DataInitializer.java](file:///c:/Users/AyushRaj/Desktop/Student_management_system/backend/src/main/java/com/student/management/config/DataInitializer.java#L83-L125), **Step 3** synced new capability permissions from `PermissionCatalog` into the `permissions` table idempotently on every startup.
2. However, **Step 4** seeded `role_permission_mapping` for `SCHOOL_ADMIN` **only** when `roleRepository.count() == 0`.
3. In existing databases (such as Neon PostgreSQL), `roleRepository.count() > 0` skipped Step 4, so the template `SCHOOL_ADMIN` role never received newly added permissions (`admission:*`, `staff:*`, `finance:*`, `communication:*`, `library:*`, `report:*`, `rbac:*`).
4. Because `ApplicationEntitlementServiceImpl` requires **both** `isSchoolEnabled` **and** `hasAnyRequiredPermission(module, effectivePermissions)`, the School Owner was denied access to the newly enabled modules.

### Resolution
- **Backend ([DataInitializer.java](file:///c:/Users/AyushRaj/Desktop/Student_management_system/backend/src/main/java/com/student/management/config/DataInitializer.java#L127-L143)):** Added an idempotent sync block (**Step 4b**) outside `if (roleRepository.count() == 0)` that looks up the template `SCHOOL_ADMIN` role (`organizationId IS NULL`) and inserts any `Permission` from `PermissionCatalog` missing from its `role_permission_mapping`.
- **Tenant Isolation Preserved:** `ApplicationEntitlementServiceImpl` continues to enforce `module.isAvailable() && schoolEnabledApps.contains(module.getCode())`, ensuring `SCHOOL_ADMIN` can access and delegate **all and only** the applications enabled for their school by Platform Control.

---

## Verification
- **Unit tests:** `PlatformAdminServiceTest` updated to verify `ACTIVE` and `SUSPENDED` organizations are rejected by `resendOnboardingInvite`.
- **Integration test:** `PlatformOnboardingIntegrationTest` verifies onboarding with 9 enabled applications, OTP verification + password setup auto-activation, `SCHOOL` login returning all 9 `authorizedApplications`, and `400 Bad Request` on `resend-invite` after activation.
- **Frontend build:** `npm run build` verified with 0 errors.
