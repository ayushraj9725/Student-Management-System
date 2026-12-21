# Communication & Notices — Baseline Guardrails & Gap Tracker

**Module Code:** `COMMUNICATION`  
**Scope:** School circulars, emergency announcements, parent-staff broadcast communication.

## Mandatory Pre-Build Guardrails
1. **Tenant Isolation (organization_id):** Every tenant-only entity must extend `TenantScopedEntity` with indexed `organization_id`. The shared `CommunicationTemplate` extends `BaseEntity` because platform defaults require `organization_id IS NULL`. Tenant overrides must bind `:organizationId` and never fall back to a platform lookup on null input. Use explicit `@Query` and `@Param` for tenant reads and matching count queries; forbid derived reads and unscoped `findAll()` or `findById(id)`.
2. **Backend Entitlement & RBAC:** Tier 1 personal inbox requires authentication, active membership and recipient ownership, not a `COMMUNICATION` subscription. Tier 2 announcements, settings, templates and delivery logs require `@RequiresApplication("COMMUNICATION")` and the applicable `@PreAuthorize` capability checks.
3. **Concurrency & Pagination:** Use DB unique constraints + `409 Conflict` handling for duplicates, and require `Pageable` (max size 100) on all list/search APIs.
4. **Diagnostics:** Trace requests by the server-generated `X-Request-ID` response header (`requestId` in logs). Keep routine polling and no-ops at DEBUG. Log actual inbox changes at INFO only after commit. Never log notification content, tokens, raw SQL, or rejected input values.
5. **Read-only enforcement:** Active members of suspended schools can view the inbox but cannot change read state. Tenant writes use a fresh organization summary, not the 30-second read cache. Membership lookup failures stop the request and return a sanitized 500, not a membership denial.

## Open Bugs / Gaps
- Phase 1: Flyway V2-to-V3 upgrade and Hibernate validation against a PostgreSQL server remain open.
