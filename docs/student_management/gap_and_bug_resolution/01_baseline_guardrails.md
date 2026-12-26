# Student Management (SIS) — Baseline Guardrails & Gap Tracker

**Module Code:** `STUDENT_MANAGEMENT`  
**Scope:** Central student profiles, enrollment history, guardian linkages, documents, lifecycle status.

## Mandatory Pre-Build Guardrails
1. **Tenant Isolation (organization_id):** Every entity must extend `TenantScopedEntity` with indexed `organization_id`; forbid unscoped `findAll()` or `findById(id)`.
2. **Backend Entitlement & RBAC:** Enforce `@RequiresApplication("STUDENT_MANAGEMENT")` and `@PreAuthorize` capability checks on all controller endpoints.
3. **Concurrency & Pagination:** Use DB unique constraints + `409 Conflict` handling for duplicates, and require `Pageable` (max size 100) on all list/search APIs.

## Reviews and open gaps
- [Step 3: decisions, fixes, test evidence and remaining limits](02_step_3_review.md)
- [Before frontend work: flow, naming and screen decisions](../ui_ux/01_flow_and_screen_planning.md)
