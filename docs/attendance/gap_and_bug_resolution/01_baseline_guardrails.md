# Attendance Management — Baseline Guardrails & Gap Tracker

**Module Code:** `ATTENDANCE`  
**Scope:** Daily student roll-call register, staff biometric logs, monthly reports.

## Mandatory Pre-Build Guardrails
1. **Tenant Isolation (organization_id):** Every entity must extend `TenantScopedEntity` with indexed `organization_id`; forbid unscoped `findAll()` or `findById(id)`.
2. **Backend Entitlement & RBAC:** Enforce `@RequiresApplication("ATTENDANCE")` and `@PreAuthorize` capability checks on all controller endpoints.
3. **Concurrency & Pagination:** Use DB unique constraints + `409 Conflict` handling for duplicates, and require `Pageable` (max size 100) on all list/search APIs.

## Open Bugs / Gaps
- *Not started yet — log module-specific gaps here during implementation.*
