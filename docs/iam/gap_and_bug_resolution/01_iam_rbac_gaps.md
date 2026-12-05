# 01. IAM & RBAC — Gaps & Concise Fixes

**Scope:** `RbacController`, `RbacServiceImpl`, `Role`, `SchoolGroup`, `Membership`, mapping tables, `GlobalExceptionHandler`.  
**Status:** All 7 gaps **FIXED** (verified by `RbacServiceTest` and `RbacControllerSecurityAndConcurrencyTest`).

---

### Gap 1: Missing DB Unique Constraint on `roles (organization_id, name)` — **FIXED**
- **Fix Applied:** Added `@UniqueConstraint(name = "uk_org_role_name", columnNames = {"organization_id", "name"})` in `Role.java`.

### Gap 2: Concurrent Check-Then-Act Crashes With HTTP 500 Instead of 409 — **FIXED**
- **Fix Applied:** Added `@ExceptionHandler(DataIntegrityViolationException.class)` in `GlobalExceptionHandler.java` returning `409 Conflict` instead of `500`, and deduplicated `permissionIds`, `roleIds`, `groupIds` via `LinkedHashSet` in `RbacServiceImpl.java`.

### Gap 3: IDOR (Missing Tenant Ownership Check) on Path-ID Endpoints — **FIXED**
- **Fix Applied:** Updated `RbacController` and `RbacService`/`RbacServiceImpl` so `assignRolesToGroup`, `assignGroupsToMember`, `assignRolesToMember`, `getMemberPermissions`, `approveMember`, and `rejectMember` all enforce `activeOrgId = requireEffectiveOrgId(orgId)` and query `findByIdAndOrganizationId(...)` (returning `404` on cross-tenant IDs).

### Gap 4: Missing `@PreAuthorize` Guards on `RbacController` — **FIXED**
- **Fix Applied:** Added `@PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'SCHOOL_ADMIN', 'ADMIN', 'HEAD_MASTER')")` to all endpoints in `RbacController.java`.

### Gap 5: Cross-Tenant Role Leakage in `assignRolesToGroup` — **FIXED**
- **Fix Applied:** Verified `role.getOrganizationId() == null || role.getOrganizationId().equals(group.getOrganizationId())` in `RbacServiceImpl.assignRolesToGroup`.

### Gap 6: Hardcoded Approver ID (`1L`) in `RbacController.approveMember` — **FIXED**
- **Fix Applied:** Replaced `1L` with `resolveAuthenticatedUserId()` reading from `TenantContextHolder` / `SecurityContextHolder` principal.

### Gap 7: N+1 Queries in `getMembershipsByStatus` — **FIXED**
- **Fix Applied:** Added `MembershipGroupMappingRepository.findAllByMembershipIdIn(...)` and `RbacServiceImpl.buildMemberSummaries(...)` to batch-load users, roles, groups, and permissions in bulk `IN` queries.
