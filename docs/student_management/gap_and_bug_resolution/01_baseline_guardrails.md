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

## Documents and Health review

| Area | Decision or remaining work |
|---|---|
| Profile completion | Resolved. [Health](../architecture/api_design/student_health.md) is optional for schools and colleges. Its local checklist does not affect the [weighted average](../architecture/api_design/student_profiles.md), registration or the overall missing list. Refusal does not require disability details. |
| Student photo | Resolved at the [document API](../architecture/api_design/student_documents.md). The built-in photo accepts JPG/JPEG or PNG up to 2 MB, even after a rename. Use the [photo picker](../../../frontend/src/components/students/StudentPhotoInput.jsx) when the profile screen is built. Existing files are not rewritten. |
| Production readiness | Deferred: [private storage](../technical_discussions/document_management/production_storage.md), malware scanning and encryption. The storage provider and key management are not decided. Masking is not encryption. |
| Other review points | Keep file metadata in version history for now. Review field-level audit, Health attachments, authorized reveal and measurement visibility before rollout. Confirm alert severity, disability declaration, realistic measurement limits and corrections to birth dates before adding new rules. |
