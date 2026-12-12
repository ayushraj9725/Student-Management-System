# 01. IAM & RBAC — Fix Verification Log

**Date:** 2026-12-04  
**Command:** `.\mvnw.cmd test -o "-Daether.syncContext.named.factory=noop" "-DargLine=-javaagent:..."`

## Test Results
- `RbacControllerSecurityAndConcurrencyTest`: **3/3 PASSED**
  - `nonAdminStaffRejectedWith403`: Verified `@PreAuthorize` blocks `STAFF` users (`403 Forbidden`).
  - `crossTenantIdorBlockedWith404`: Verified School A admin cannot approve or inspect School B `memberId` (`404 Not Found`).
  - `concurrentCreateCustomRoleHandledCleanly`: Fired 5 simultaneous `POST /api/v1/iam/roles` threads with duplicate `permissionIds`; verified **1 × `201 Created`**, **4 × `409 Conflict`**, **0 × `500`**.
- `RbacServiceTest`: **7/7 PASSED**
  - Verified `provisionStaffUser`, `updateMembershipStatus`, cross-tenant `assignRolesToGroup` rejection, and foreign-org `approveStaffMembership` rejection.
- Full Backend Suite: **37/38 PASSED** (1 pre-existing message assertion failure in `AuthServiceTest.login_platformScope_regularUser_throwsForbiddenException`, to be addressed in `02. Authentication & Users`).
