# Communication & Notification Management — Documentation Hub & Execution Plan

Central hub and phase-by-phase production implementation tracker for the **`COMMUNICATION`** module (`/{slug}/communication` + Global Notification Bell).

---

## Quick Navigation
- **Requirements:**
  - [01_communication_and_notification_requirements.md](./requirements/01_communication_and_notification_requirements.md)
- **Architecture & API Design:**
  - [01_communication_base_architecture_and_schema.md](./architecture/01_communication_base_architecture_and_schema.md)
  - [02_communication_api_contract.md](./architecture/02_communication_api_contract.md)
- **Technical Discussions & Capacity Math:**
  - [01_fast_delivery_chunked_fanout_and_kafka_websocket_tradeoffs.md](./technical_discussions/01_fast_delivery_chunked_fanout_and_kafka_websocket_tradeoffs.md)
  - [02_capacity_planning_and_100_school_scale_math.md](./technical_discussions/02_capacity_planning_and_100_school_scale_math.md)
- **Guardrails & Gap Tracker:**
  - [01_baseline_guardrails.md](./gap_and_bug_resolution/01_baseline_guardrails.md)
- **Testing & Failure Audit (Created in Phase 6):**
  - `testing/01_communication_test_plan_and_failure_audit.md` *(Pending)*
- **Two-Tenant Manual Test Guide (Platform + IAM + Communication):**
  - [02_two_tenant_manual_test_guide_setup_platform_iam.md](./testing/02_two_tenant_manual_test_guide_setup_platform_iam.md)
  - [03_two_tenant_manual_test_guide_communication.md](./testing/03_two_tenant_manual_test_guide_communication.md)
  - [04_two_tenant_manual_test_guide_security_and_coverage.md](./testing/04_two_tenant_manual_test_guide_security_and_coverage.md)


---

## Governing Engineering Standards (Enforced on Every Phase)
1. **SOLID, DRY & Zero Bloat (`docs/01_rules_and_regulations.md`):** Strict layer separation (`Controller -> Service -> Repository -> DB`), `/api/v1` versioning (`${api.prefix:/api/v1}/{slug}/...`), Jakarta `@Valid` server validation + client validation, centralized `GlobalExceptionHandler` error envelopes.
2. **Modular Monolith & Tenant Isolation (`docs/10_*` & `01_baseline_guardrails.md`):** Zero cross-module SQL FKs; tenant-only entities extend `TenantScopedEntity` with indexed `organization_id`. `CommunicationTemplate` extends `BaseEntity` directly because platform defaults have a null organization. Use explicit multiline `@Query` with `@Param` bindings for reads and matching page counts, never derived or unscoped reads. Enforce `@RequiresApplication("COMMUNICATION")` + `@PreAuthorize("@perm.has(...)")`; `Pageable` max size `100`; DB unique constraints + `409 Conflict`.
3. **PostgreSQL Prod + H2 Test Portability:** Flyway `V3__create_communication_schema.sql` (`ddl-auto: validate` in prod), portable `TEXT` JSON columns in JPA entities, and a dialect-aware helper using PostgreSQL `UNNEST` + `FOR UPDATE SKIP LOCKED` in prod/dev and portable JDBC batch/lock on H2 tests.
4. **Testing Mandate (`docs/testing/00_engineering_testing_rules_and_quality_mandate.md`):** JUnit 5 + Mockito unit tests at the end of **every** phase, full 5-dimension integration & penetration suite at Phase 6, and mandatory 5-Point Failure Mode Audit before sign-off.

---

## Phase-by-Phase Production Execution Plan

| Phase | Milestone | Verification Gate | Status |
| :--- | :--- | :--- | :--- |
| **Phase 1** | Flyway Migration (`V3`), Entities, Repositories & Public API (`communication.api`) | `@DataJpaTest` tenant isolation + unique constraint tests | `[x] Passed` |
| **Phase 2** | Tier-1 Personal In-App Inbox (`InboxService` + `InboxController`) | `InboxServiceTest`, `InboxControllerTest`, `CommunicationRepositoryTest` | `[x] Passed` |
| **Phase 3** | Audience Resolver, XSS-Safe Template Renderer & Email Channel Adapter | `IamAudienceResolverTest`, `TemplateRendererServiceTest`, `EmailChannelAdapterTest` | `[x] Passed` |
| **Phase 4** | Transactional Outbox Engine, `NotificationDispatchPort`, Broadcast & Settings Controllers | Unit tests for Outbox retries/DLQ, Option-2 gating, Announcement & Settings services | `[x] Passed (4A engine, 4B announcements, 4C settings)` |
| **Phase 5** | Live Phase-1 IAM Integration (`IAM_ROLE_ASSIGNED`, `IAM_MEMBERSHIP_STATUS_CHANGED`) | IAM unit tests verifying event dispatch & non-rollback on failure | `[x] Passed` |
| **Phase 6** | Full 5-Dimension Backend Integration, Penetration Tests & 5-Point Failure Audit | `CommunicationModuleIntegrationTest` + full `mvn test` regression | `[x] Passed` |
| **Phase 7** | Frontend Next.js 15 Global Notification Bell + `/{slug}/communication` Workspace | `npm run build` clean compile + persona UI verification | `[ ] Pending` |

---

### Detailed Phase Breakdown

#### Phase 1 — Flyway Migration, Entities, Repositories & Public API (`communication.api`)
- [x] Create `backend/src/main/resources/db/migration/V3__create_communication_schema.sql` (7 `comm_*` tables + composite/partial indexes) and sync `schema.sql`.
- [x] Create 7 JPA entities extending `TenantScopedEntity` / `BaseEntity` (`comm_tenant_settings`, `comm_templates`, `comm_event_channel_rules`, `comm_announcements`, `comm_user_notifications`, `comm_delivery_logs`, `comm_outbox_jobs`).
- [x] Define 13 explicit JPQL reads across seven repositories. Bind `:organizationId` for tenant reads and `:recipientUserId` for inbox reads, including page counts. Only `findPlatformDefaults()` selects `organizationId IS NULL`.
- [x] Create public `communication/api/*` contract (`NotificationDispatchPort`, `NotificationRequest`, `AudienceSpec`, `AudienceTargetType`, `NotificationCategory`, `NotificationChannel`, `NotificationPriority`).
- [x] Create `CommunicationEventCatalog` (17 system event codes) and idempotent `CommunicationTemplateSync` (`ApplicationRunner`) for platform default templates.
- [x] **Unit/Slice Gate:** Verify tenant-scoped repository queries and DB unique constraints via JUnit tests.

**Verification:** `NotificationContractTest`, `CommunicationRepositoryTest`, and `CommunicationTemplateSyncTest` passed (14 tests). Full backend suite with the H2 profile: 82 passed, no skips. Hibernate statement counts: two statements (content and count) for full inbox pages of 1 and 4 rows and full announcement and delivery log pages of 2 rows; one for the unread count and one for repeat startup with 36 defaults already present.

V3 matched the development schema and ran twice on in-memory PGlite, including checks for default-template uniqueness and announcement deduplication. A Flyway upgrade from V2 and Hibernate validation against a PostgreSQL server remain to be verified before deployment.

#### Phase 2 — Tier-1 Personal In-App Inbox (`InboxService` + `InboxController`)
- [x] Implement `InboxService` / `InboxServiceImpl` with page-size cap (`<= 100`) and strict `organizationId + recipientUserId` ownership enforcement (`404` on foreign ID).
- [x] Implement `InboxController` (`/api/v1/{slug}/notifications`: `GET /unread-count`, `GET /`, `PATCH /{id}/read`, `PATCH /read-all`) under Tier-1 active tenant membership (Option 2).
- [x] **Unit Gate:** `InboxServiceTest` covering happy paths, page-size boundaries, cross-user/cross-tenant `404`, and zero-unread edge cases.

**Verification:** 26 Communication tests and 94 total backend tests passed on H2 with no skips. MockMvc exercised all four routes with the tenant and authentication filters, including a school without `COMMUNICATION`, inactive members, validation, ownership, filters, sorting and repeat reads. Repository tests measured one statement for the unread count and highest unread ID (`null` when empty), two for a full page including its count, and one for each successful single or bulk update. A repeated single read uses a scoped lookup to return the original timestamp. These counts exclude authentication and do not measure production PostgreSQL latency.

#### Phase 2A — Logging, Error Handling & Read-Only Hardening
- [x] Server-generated `X-Request-ID` (`RequestIdFilter`) exposed in responses and logs as `requestId`; request ID, tenant and user propagate to async workers and are restored afterwards.
- [x] `ApiErrorWriter` produces the standard timestamped JSON envelope for filter-level errors; unexpected failures return stable sanitized messages and are logged once, without raw exception messages or stack traces.
- [x] `TenantContextFilter`: membership/organization lookup failures return a sanitized `500` instead of being treated as JWT problems; suspended-tenant message fixed; writes read a fresh organization summary (reads keep the 30-second cache).
- [x] `InboxServiceImpl` rejects writes for suspended tenants; polling and no-ops log at DEBUG, changes log at INFO only after commit. `CommunicationTemplateSync` logs started, created, unchanged, conflict and failure outcomes.

**Verification:** Full backend suite on H2: 102 passed, no failures or skips. New tests cover request ID, sanitized failures, rollback logging, concurrent reads, suspension and reactivation, revoked membership, and async cleanup. Not covered: PostgreSQL and a multi-instance deployment.

#### Phase 3 — Audience Resolver, Template Renderer & Email Channel Adapter
- [x] `AudienceResolver` strategy + `IamAudienceResolver` + `AudienceResolverRegistry`. IAM exposes the read-only `iam.api.AudienceDirectory` (explicit JPQL in `AudienceDirectoryRepository`, `ACTIVE` + `organizationId`, keyset chunks of at most 200); Communication never touches IAM repositories.
- [x] `TemplateRendererService`: allowlisted `{{placeholders}}` (`schoolName`, `recipientName`, `title`, `message`, `actionUrl`), HTML-escaped email, header-safe subject, `actionUrl` limited to http(s) or site-relative links, no value logging.
- [x] `NotificationChannelAdapter` + `EmailChannelAdapter` (`Semaphore(10)`, school name through subject/body templates). `EmailNotificationService.sendEmail` reports the real outcome (`SENT`, `NOT_CONFIGURED`, `FAILED`); an unconfigured provider is recorded as `SKIPPED`, never `SENT`.
- [x] **Unit Gate:** `AudienceDirectoryTest`, `IamAudienceResolverTest`, `TemplateRendererServiceTest`, `EmailChannelAdapterTest`.

**Verification:** 26 new tests; full backend suite on H2: 128 passed, no failures or skips. The audience queries ran against a real database (school isolation, inactive members excluded, roles inherited through groups, one statement per chunk). The 10-send limit was measured under 80 concurrent sends. Not covered: a live Brevo/SMTP send and PostgreSQL execution plans.

#### Phase 4 — Transactional Outbox Engine, Broadcasts & Tenant Governance Controllers
- [x] **4A** Configure dedicated bounded `communicationTaskExecutor` (`CommunicationExecutorConfig`, 4-12 threads, queue 200, rejects instead of running on a request thread), isolated from `tenantTaskExecutor` (protects IAM OTPs). Each job sets and always clears its own school context and request ID in `OutboxProcessorService`.
- [x] **4A** Implement dialect-aware `OutboxProcessorService`: `AFTER_COMMIT` fast-path + `@Scheduled` safety-net poller (`FOR UPDATE SKIP LOCKED` on PostgreSQL), explicit `try / finally { TenantContextHolder.clear(); }`, zero DB connection held during HTTP/SMTP I/O, chunked `UNNEST` bulk insert (`ON CONFLICT DO NOTHING`) + checkpoint cursor, backoff (`1m -> 5m -> DEAD_LETTER`), stale-lock recovery, per-tenant fair batch cap, and nightly 7d/180d cleanup.
- [x] **4A** Implement `NotificationDispatchServiceImpl` (`NotificationDispatchPort`) enforcing Option 2 (always In-App; external Email only when `COMMUNICATION` flag + `email_sync_enabled` + the event rule are ON). It joins the caller's transaction (the app's JPA transaction manager does not allow nested transactions), so a job exists only if the business change committed, and it never throws to the caller.
- [x] **4B** Implement `AnnouncementServiceImpl` + `AnnouncementController` (`@RequiresApplication("COMMUNICATION")`, `202 Accepted`, `POST/GET /announcements`, `GET /announcements/{id}` with delivery counts, `GET /audience-options`). Repeating a publish key returns the first announcement; `syncEmail=true` is refused with a clear message when the school has email sync off.
- [x] **4C** Implement `CommunicationSettingsServiceImpl` + `CommunicationSettingsController` (`communication:manage`: settings, event-rules, templates, delivery-logs). In-app cannot be switched off; templates accept only the 5 allowed placeholders; school wording replaces the platform default on the next message.
- [x] **Unit Gate:** `AnnouncementControllerTest`, `CommunicationSettingsControllerTest`, `NotificationDispatchServiceTest`, `OutboxEngineTest`, `OutboxMaintenanceTest`.

**Phase 4 final verification:** full backend suite on H2: 161 passed, no failures or skips (4B adds 7 tests, 4C adds 5). The engine's database check runs once a minute (`communication.outbox.poll-interval-ms`, default 60000); new jobs wake it immediately, so the minute only covers restarts and email retries. Delivery logs hold the recipient email address, so they are visible only to `communication:manage`. The sender reply-to address is stored but not yet applied to outgoing mail (mail still uses the platform reply-to).

**4A verification:** full backend suite on H2: 149 passed, no failures or skips. `OutboxEngineTest` (fan-out across a 200-recipient chunk boundary, school isolation, entitlement, email retry of only the failed recipients, dead letter, resume after a checkpoint, rollback leaves no job), `OutboxMaintenanceTest` (fair per-school claim, two instances never share a job, stale recovery, retention, context cleanup), `NotificationDispatchServiceTest`, `ExternalDeliveryPolicyTest`. The PostgreSQL-only SQL (`V4` migration run twice, `ON CONFLICT DO NOTHING` bulk insert, dedupe indexes, window-function claim query, `FOR UPDATE SKIP LOCKED`) ran on in-memory PGlite. The outbox engine is on by default (`communication.outbox.enabled`) and off in the H2 test profile. Not covered: a real PostgreSQL server, a live mail send, and a multi-instance deployment.

#### Phase 5 — Live Phase-1 IAM Integration
- [x] `RbacServiceImpl` uses a small `IamNotifier` that calls only the public `NotificationDispatchPort` (no Communication internals).
- [x] `IAM_ROLE_ASSIGNED`: when a role or a group is really added to a staff member (repeating an assignment that already exists sends nothing). `IAM_MEMBERSHIP_STATUS_CHANGED`: when an account is approved (including approval with roles) or reactivated after suspension. Only the affected person is told; suspending or rejecting sends nothing. Notification problems are logged and never undo the IAM change.
- [x] **Unit Gate:** `IamNotificationTest` (exact payloads, no duplicates, failure isolation) and `IamNotificationFlowTest` (real database and engine: bell and email reach only that person, school without `COMMUNICATION` gets the bell only, a rolled-back change sends nothing).

**Verification:** full backend suite on H2: 171 passed, no failures or skips (Phase 5 adds 10 tests). `rejectStaffMembership` and `provisionStaffUser` do not notify yet; say if you want a welcome or rejection message there.

#### Phase 6 — Full 5-Dimension Backend Integration Suite & Failure Audit
- [x] Build `CommunicationModuleIntegrationTest` (9 scenarios: principal broadcast to staff bell, cross-school attacks and fake tenant headers, foreign audience IDs, per-school settings, double submit from two tabs, mail outage and recovery, hostile text in email, abuse inputs, suspended school and staff). Option-2 gating, permission personas and the IAM end-to-end flow are covered in the controller tests and `IamNotificationFlowTest`.
- [x] Document 5-Point Failure Mode Audit and test ledger in `docs/communication/testing/01_communication_test_plan_and_failure_audit.md`. Two real defects were found and fixed by this audit (see below).
- [x] Run full backend regression (`mvn test`): 181 passed, no failures or skips.

**Follow-up after Phase 6 (backend suite: 185 passed):** school reply-to address now applied to outgoing email; delivery logs older than 180 days are deleted nightly (`V5` index); new staff receive an in-app welcome. Still open and listed in the audit document: real PostgreSQL, live email and multi-server testing, and the rejected-staff message.

**Defects found and fixed in Phase 6:** (1) two simultaneous publishes with the same key could leave an announcement stuck on PROCESSING; the second request is now rolled back with 409. (2) a broadcast running longer than 5 minutes could be taken for a crashed one and restarted; each saved chunk now refreshes the job's lock time.

#### Phase 7 — Frontend Next.js 15 Integration (`Global Bell` + `/{slug}/communication`)
- [ ] Create `frontend/src/services/communicationService.js` and `frontend/src/hooks/useNotifications.js` (visibility-aware smart polling with 50–70s jitter).
- [ ] Wire live Notification Bell dropdown inside `frontend/src/components/workspace/WorkspaceTopbar.jsx` (Tier 1 for all tenant users).
- [ ] Create `frontend/src/app/[slug]/communication/page.jsx` + modular UI components (`AnnouncementsList`, `AnnouncementDetailDrawer`, `ComposeAnnouncementModal`, `CommunicationSettingsPanel`, `DeliveryLogsTable`) with strict tenant slug guard, RBAC button/tab gating, and client validation.
- [ ] Update `frontend/src/config/workspaceNavigation.js` `COMMUNICATION` routes to `/{slug}/communication`.
- [ ] **Verification Gate:** Clean `npm run build` + persona UI verification.
