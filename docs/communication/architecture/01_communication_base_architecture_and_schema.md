# Communication & Notification Management — Base Architecture & Database Design

**Module Code:** `COMMUNICATION` (`com.student.management.communication`)
**Prerequisite Spec:** `docs/communication/requirements/01_communication_and_notification_requirements.md`
**Platform Alignment:** Modular Monolith (`docs/10_modular_monolith_architecture_and_visibility_guide.md`), Java 21 + Spring Boot Concurrency (`docs/technical_discussions/02_concurrency_threads_and_executor_architecture.md`)
**Status:** Architecture Blueprint (Pre-API Contract & Pre-Implementation)

---

## 1. Executive Architectural Thesis

We need a multi-tenant notification backbone that is:
1. **Strictly Tenant-Isolated** — zero cross-tenant data or message leakage across both synchronous HTTP threads and asynchronous background workers.
2. **Reliable & Fast** — sending an announcement to 1,000 school members must return HTTP `202 Accepted` in `< 150ms`, never lose messages on server restart, and never fail a business transaction if an external email provider is down.
3. **Cost-Effective Today, Enterprise-Scalable Tomorrow** — **$0 extra infrastructure cost** on our current Neon/PostgreSQL + Render/Vercel stack, with clean seams to plug in AWS SQS, AWS SES, WhatsApp Business API, SMS, and SSE/Redis later without rewriting business logic.

---

## 2. How Big Enterprise SaaS Companies Solve This — & Our Cost-Effective Tradeoffs

Large multi-tenant SaaS platforms (**Salesforce, Workday, Slack, Stripe, HubSpot**) all converge on the same 5 architectural patterns for notifications—but they deploy heavy managed infrastructure for each. Below is what big tech uses, why it works, and the **smart cost-effective implementation** we adopt for v1.

### 2.1 Enterprise Patterns & Tradeoff Matrix

| Architectural Concern | Big-Tech / Hyper-Scale Approach | Cost & Ops Burden | Our v1 Smart-Scale Choice (**$0 Extra Infra**) | When to Upgrade (Exact Trigger) |
| :--- | :--- | :--- | :--- | :--- |
| **Async Job Queue & Reliability** | Apache Kafka / AWS SQS + Debezium CDC Outbox | High ($150–$600/mo + broker ops) | **PostgreSQL Transactional Outbox** (`comm_outbox_jobs`) + `SELECT ... FOR UPDATE SKIP LOCKED` + Spring `@Async` fast-path | > 50,000 external messages/hour or > 100 schools broadcasting simultaneously → swap poller to **AWS SQS** |
| **In-App Fan-Out Model** | Hybrid Fan-Out (Write for small groups, Read-merge for millions) | Medium-High (cache invalidation complexity) | **Bounded Fan-Out on Write** into `comm_user_notifications` in batches (schools typically have 50–3,000 users; batch inserts take < 50ms) | Single tenant > 20,000 users receiving one broadcast → switch tenant-wide broadcasts to read-merge |
| **Real-Time Bell Updates** | Dedicated WebSocket Gateway + Redis Pub/Sub | High (sticky sessions, RAM per socket, Redis cost) | **Smart Polling** (fetch unread count on route change + every 45–60s when tab is active) | Need sub-second live alerts across thousands of open tabs → upgrade to **SSE (Server-Sent Events)** |
| **External Channel Providers** | Microservice per channel (Email, WhatsApp, SMS, Push) | High (multi-service deployment) | **Modular Channel Adapter Pattern** (`NotificationChannelAdapter`) inside `communication/channel/` reusing existing Brevo/SMTP `EmailNotificationService` | > 100k emails/month → add **AWS SES** adapter; WhatsApp/SMS → plug in Meta/MSG91 adapter |
| **Noisy-Neighbor Isolation** | Per-tenant Kafka partitions / dedicated worker pools | High | **Fair Per-Tenant Batch Caps** in Outbox Worker (e.g., max 50 external dispatches per tenant per poll tick) + dedicated bounded executor | Enterprise dedicated-tier tenants → isolated worker queue per tier |

### 2.2 Why PostgreSQL Transactional Outbox Wins for v1
Instead of adding Redis, RabbitMQ, or Kafka right now:
- **Atomic Consistency:** The announcement/business record and its `comm_outbox_jobs` entry commit in the **exact same PostgreSQL transaction**. No phantom emails on rollback; no lost jobs if Render/ECS restarts mid-request.
- **Horizontal Multi-Instance Safe:** PostgreSQL's `SELECT ... FOR UPDATE SKIP LOCKED` natively coordinates multiple backend instances without distributed locks or Redis—two instances will **never** grab the same outbox job.
- **Zero Lock-In:** The outbox processor sits behind an internal interface. Moving to AWS SQS later only replaces the queue transport—zero changes to IAM, Student, Attendance, Fees, or Channel Adapters.

---

## 3. High-Level Architecture & Execution Flow

```mermaid
flowchart TB
    subgraph Producers["1. Producers (Strictly Decoupled)"]
        UI["Communication App UI<br/>/{slug}/communication"]
        IAM["IAM Module<br/>(Role/Group/Status Events)"]
        FUT["Future Modules<br/>(Student, Attendance, Fees, Exams...)"]
    end

    subgraph PublicAPI["2. Public Integration Contract (communication.api)"]
        PORT["NotificationDispatchPort /<br/>CommunicationDomainEvent"]
    end

    subgraph Core["3. Communication Core (ACID Transaction)"]
        GUARD["Tenant Guard +<br/>@RequiresApplication + RBAC"]
        ORCH["NotificationOrchestratorService"]
        AUD["AudienceResolverRegistry<br/>(IAM Resolver v1 -> Student/Parent v2)"]
        TPL["TemplateRenderer &<br/>EventChannelRuleResolver"]
        DB_TX[("PostgreSQL ACID Commit:<br/>1. comm_announcements<br/>2. comm_user_notifications (In-App)<br/>3. comm_outbox_jobs (PENDING)")]
    end

    subgraph AsyncEngine["4. Reliable Async Dispatch Engine"]
        FAST["@TransactionalEventListener(AFTER_COMMIT)<br/>Fast-Path Wakeup (<100ms)"]
        POLL["@Scheduled Safety-Net Poller (60s)<br/>FOR UPDATE SKIP LOCKED"]
        EXEC["communicationTaskExecutor<br/>(Bounded Pool + Explicit TenantContext)"]
        ADAPT["ChannelAdapterRegistry"]
        EMAIL["EmailChannelAdapter<br/>(Brevo HTTPS / SMTP)"]
        WA["WhatsAppChannelAdapter<br/>(Future Plug-In)"]
        SMS["SmsChannelAdapter<br/>(Future Plug-In)"]
        LOG[("comm_delivery_logs<br/>(QUEUED -> SENT / FAILED)")]
    end

    UI --> GUARD --> ORCH
    IAM --> PORT --> ORCH
    FUT --> PORT --> ORCH
    ORCH --> AUD
    ORCH --> TPL
    ORCH --> DB_TX

    DB_TX -.-> FAST --> EXEC
    DB_TX -.-> POLL --> EXEC
    EXEC --> ADAPT
    ADAPT --> EMAIL --> LOG
    ADAPT -.-> WA -.-> LOG
    ADAPT -.-> SMS -.-> LOG
```

### 3.1 Two Execution Paths: Small Event vs. Large Broadcast
1. **Small System Event (1–20 recipients, e.g., IAM Role Assigned, Student Absent):**
   - Inside the transaction (or immediately after commit): resolve recipients → insert `comm_user_notifications` rows (In-App instant!) → if Email sync is enabled, insert `DISPATCH_EXTERNAL_CHANNEL` job(s) into `comm_outbox_jobs` → `AFTER_COMMIT` fast-path dispatches email asynchronously within ~100–300ms.
2. **Large Manual Broadcast (50–3,000 recipients, e.g., School-Wide Circular):**
   - HTTP `POST` validates RBAC + tenant entitlement, saves `comm_announcements` (`status = PROCESSING`) and **one** `FANOUT_ANNOUNCEMENT` job in `comm_outbox_jobs`, and returns `202 Accepted` immediately!
   - Background worker resolves the audience (strictly scoped to `organization_id`), batch-inserts `comm_user_notifications` in chunks of 200 (PostgreSQL batch insert), and—**only if external sync was selected**—enqueues external delivery jobs with per-tenant fair throttling.


---

## 4. Deep Dive: Reliability, Speed & Strict Tenant Isolation in Async Processing

### 4.1 Why Naive `@Async` Is Dangerous in Multi-Tenant SaaS
Simply calling `@Async emailService.send(...)` from a controller or service creates four production failure modes:
1. **Phantom Notifications:** Email fires before the DB transaction commits; if the transaction rolls back, the recipient got a false alert.
2. **Silent Data Loss on Restart:** In-memory Spring async queues vanish on Render/ECS deploy or pod restart mid-broadcast.
3. **Cross-Tenant Thread Pollution:** A background scheduler thread does **not** have an HTTP request `TenantContextFilter`. If one job sets `TenantContext` and fails to clear it, the next job on that pooled thread can read another school's data.
4. **Noisy-Neighbor Starvation:** School A broadcasting 2,000 emails on the shared `tenantTaskExecutor` could exhaust SMTP/HTTP threads and delay OTP login emails for School B.

### 4.2 Five Engineering Guarantees in Our Design

1. **Dedicated Bounded Executor (`communicationTaskExecutor`):**
   - Separate from `tenantTaskExecutor` (which serves critical IAM OTP & login emails) so bulk school circulars can **never** starve login/OTP delivery.
   - Bounded concurrency (e.g., `corePoolSize = 4`, `maxPoolSize = 12`, `queueCapacity = 200`, `CallerRunsPolicy` avoided on HTTP threads—poller simply picks up next tick).
   - Uses our existing `TenantContextTaskDecorator` pattern (`AsyncConcurrencyConfig.java`) for fast-path `@Async` invocations.
2. **Explicit `TenantContext` Binding in Poller Workers (Zero Leakage):**
   - Every row in `comm_outbox_jobs` persists `organization_id BIGINT NOT NULL`.
   - When the poller claims a job, the worker constructs a scoped `TenantContext(null, job.getOrganizationId(), ...)` inside `try { ... } finally { TenantContextHolder.clear(); }`.
   - Every repository call inside the worker explicitly passes `organizationId` (never relies solely on implicit thread state).
3. **Double-Verified Audience Boundary:**
   - Before creating any `comm_user_notifications` or `comm_delivery_logs` row, `AudienceResolver` resolves targets **strictly via tenant-scoped membership/directory queries** (`WHERE organization_id = :orgId AND status = 'ACTIVE'`).
   - Even if a malicious payload passes another tenant's `userId` in `INDIVIDUAL_USERS`, it is silently filtered out because that user has no active membership in `organizationId`.
4. **Idempotency & Safe Retries with Exponential Backoff:**
   - Each job carries a deterministic `idempotency_key` (unique per `(organization_id, idempotency_key)`), preventing duplicate emails on double-click or concurrent retry.
   - Retry schedule on transient provider failure (Brevo/SMTP timeout, 5xx):
     - Attempt 1 fails → retry in **1 minute**
     - Attempt 2 fails → retry in **5 minutes**
     - Attempt 3 fails → mark `DEAD_LETTER` (`comm_delivery_logs.status = 'FAILED'`, store `error_message`) so School Admin sees the failure transparently in Delivery Logs.
   - **Stale Lock Recovery:** If a server crashes while a job is `PROCESSING` (`locked_at < NOW() - INTERVAL '5 minutes'`), the safety-net poller reclaims and retries it automatically.
5. **Noisy-Neighbor Fair Scheduling:**
   - The poller claims jobs in bounded batches (e.g., max **50 jobs per tick** total, capped at **20 external dispatches per tenant per tick** using a window query `ROW_NUMBER() OVER (PARTITION BY organization_id ORDER BY created_at)`).
   - Result: Even if School A queues 1,500 emails, School B's urgent absence alert dispatches on the very next tick!

---

## 5. Database Schema Design (PostgreSQL)

### 5.1 Modular Monolith Schema Rules Applied
- All primary keys use `BIGSERIAL` (`Long`) and audit fields match `BaseEntity` (`created_at`, `updated_at`, `created_by BIGINT`, `updated_by BIGINT`) and `TenantScopedEntity` (`organization_id BIGINT NOT NULL`).
- **Zero Cross-Module Foreign Keys:** Tables do **not** declare SQL `REFERENCES organizations(id)`, `REFERENCES users(id)`, or `REFERENCES school_groups(id)`. Logical IDs are stored and enforced at the service/application layer so `communication` can later be extracted to its own database or microservice with zero schema surgery.
- **Prefix `comm_`:** Clean namespace ownership for all 7 tables.

### 5.2 Entity Relationship Diagram

```mermaid
erDiagram
    COMM_TENANT_SETTINGS {
        bigint id PK
        bigint organization_id UK
        varchar sender_display_name
        varchar reply_to_email
        boolean email_sync_enabled
        boolean whatsapp_sync_enabled
        boolean sms_sync_enabled
    }

    COMM_TEMPLATES {
        bigint id PK
        bigint organization_id "NULL = Platform Default"
        varchar template_key
        varchar channel "IN_APP | EMAIL | WHATSAPP | SMS"
        varchar subject_template
        text body_template
        varchar external_template_id "Future WhatsApp/DLT ID"
        boolean is_active
    }

    COMM_EVENT_CHANNEL_RULES {
        bigint id PK
        bigint organization_id
        varchar event_code
        boolean in_app_enabled
        boolean email_enabled
        boolean whatsapp_enabled
        boolean sms_enabled
    }

    COMM_ANNOUNCEMENTS {
        bigint id PK
        bigint organization_id
        varchar title
        text message
        varchar category
        varchar priority
        varchar action_url
        varchar audience_type
        jsonb audience_targets_json
        jsonb channels_json
        int total_recipients
        varchar status "PROCESSING | COMPLETED | PARTIAL_FAILURE"
        bigint published_by
        timestamptz published_at
    }

    COMM_USER_NOTIFICATIONS {
        bigint id PK
        bigint organization_id
        bigint recipient_user_id
        varchar source_type "ANNOUNCEMENT | SYSTEM_EVENT"
        bigint source_id
        varchar event_code
        varchar title
        text message
        varchar category
        varchar priority
        varchar action_url
        boolean is_read
        timestamptz read_at
    }

    COMM_DELIVERY_LOGS {
        bigint id PK
        bigint organization_id
        varchar source_type
        bigint source_id
        bigint recipient_user_id
        varchar recipient_address
        varchar channel "EMAIL | WHATSAPP | SMS"
        varchar status "QUEUED | SENT | FAILED | SKIPPED"
        varchar provider_name
        varchar provider_message_id
        text error_message
        int attempt_count
        timestamptz sent_at
    }

    COMM_OUTBOX_JOBS {
        bigint id PK
        bigint organization_id
        varchar job_type "FANOUT_ANNOUNCEMENT | DISPATCH_EXTERNAL"
        bigint reference_id
        varchar idempotency_key
        jsonb payload_json
        varchar status "PENDING | PROCESSING | COMPLETED | DEAD_LETTER"
        int attempt_count
        int max_attempts
        timestamptz next_retry_at
        timestamptz locked_at
        varchar locked_by
    }

    COMM_ANNOUNCEMENTS ||--o{ COMM_USER_NOTIFICATIONS : "fans out to (logical source_id)"
    COMM_ANNOUNCEMENTS ||--o{ COMM_DELIVERY_LOGS : "tracks external sends (logical source_id)"
    COMM_ANNOUNCEMENTS ||--o{ COMM_OUTBOX_JOBS : "queues async work (logical reference_id)"
```

### 5.3 PostgreSQL DDL (Production-Ready Reference)

```sql
-- ============================================================================
-- COMMUNICATION & NOTIFICATION MODULE SCHEMA (module.communication)
-- Zero cross-module SQL foreign keys; strict organization_id scoping on every table.
-- ============================================================================

-- 1. Per-Tenant Communication Settings (1 row per school)
CREATE TABLE IF NOT EXISTS comm_tenant_settings (
    id                      BIGSERIAL PRIMARY KEY,
    organization_id         BIGINT NOT NULL,
    sender_display_name     VARCHAR(150) NOT NULL,
    reply_to_email          VARCHAR(150) NULL,
    email_sync_enabled      BOOLEAN NOT NULL DEFAULT TRUE,
    whatsapp_sync_enabled   BOOLEAN NOT NULL DEFAULT FALSE,  -- Future channel flag
    sms_sync_enabled        BOOLEAN NOT NULL DEFAULT FALSE,  -- Future channel flag
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by              BIGINT NULL,
    updated_by              BIGINT NULL,
    CONSTRAINT uk_comm_settings_org UNIQUE (organization_id)
);

-- 2. Message Templates (organization_id IS NULL => Platform Default; non-NULL => Tenant Override)
CREATE TABLE IF NOT EXISTS comm_templates (
    id                      BIGSERIAL PRIMARY KEY,
    organization_id         BIGINT NULL,
    template_key            VARCHAR(100) NOT NULL,           -- e.g., 'IAM_ROLE_ASSIGNED', 'GENERAL_ANNOUNCEMENT'
    channel                 VARCHAR(30) NOT NULL,            -- 'IN_APP', 'EMAIL', 'WHATSAPP', 'SMS'
    subject_template        VARCHAR(255) NULL,               -- Used for EMAIL / IN_APP title
    body_template           TEXT NOT NULL,                   -- Supports {{recipientName}}, {{schoolName}}, etc.
    external_template_id    VARCHAR(150) NULL,               -- Future: WhatsApp Meta template name / India SMS DLT ID
    is_active               BOOLEAN NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by              BIGINT NULL,
    updated_by              BIGINT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_comm_tpl_org_key_channel
    ON comm_templates (COALESCE(organization_id, 0), template_key, channel);

-- 3. Tenant Event-to-Channel Sync Matrix (Which system events sync externally)
CREATE TABLE IF NOT EXISTS comm_event_channel_rules (
    id                      BIGSERIAL PRIMARY KEY,
    organization_id         BIGINT NOT NULL,
    event_code              VARCHAR(100) NOT NULL,           -- e.g., 'IAM_ROLE_ASSIGNED', 'ATTENDANCE_ABSENT'
    in_app_enabled          BOOLEAN NOT NULL DEFAULT TRUE,
    email_enabled           BOOLEAN NOT NULL DEFAULT FALSE,
    whatsapp_enabled        BOOLEAN NOT NULL DEFAULT FALSE,  -- Future
    sms_enabled             BOOLEAN NOT NULL DEFAULT FALSE,  -- Future
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by              BIGINT NULL,
    updated_by              BIGINT NULL,
    CONSTRAINT uk_comm_rule_org_event UNIQUE (organization_id, event_code)
);

-- 4. Human-Authored Announcements & Circulars (/{slug}/communication)
CREATE TABLE IF NOT EXISTS comm_announcements (
    id                      BIGSERIAL PRIMARY KEY,
    organization_id         BIGINT NOT NULL,
    title                   VARCHAR(200) NOT NULL,
    message                 TEXT NOT NULL,                   -- Text-only in v1 (no attachments)
    category                VARCHAR(40) NOT NULL,            -- 'GENERAL', 'ACADEMIC', 'STAFF', 'STUDENT_PARENT', 'URGENT'
    priority                VARCHAR(20) NOT NULL DEFAULT 'NORMAL', -- 'NORMAL', 'IMPORTANT', 'URGENT'
    action_url              VARCHAR(500) NULL,
    audience_type           VARCHAR(50) NOT NULL,            -- 'ALL_TENANT_USERS', 'SCHOOL_GROUPS', 'ROLES', 'INDIVIDUAL_USERS', ...
    audience_targets_json   JSONB NOT NULL DEFAULT '[]'::jsonb, -- Array of target IDs (groupIds, roleIds, userIds, classIds)
    channels_json           JSONB NOT NULL DEFAULT '["IN_APP"]'::jsonb, -- Selected channels e.g. ["IN_APP", "EMAIL"]
    total_recipients        INT NOT NULL DEFAULT 0,
    status                  VARCHAR(30) NOT NULL DEFAULT 'PROCESSING', -- 'PROCESSING', 'COMPLETED', 'PARTIAL_FAILURE'
    published_by            BIGINT NOT NULL,
    published_at            TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by              BIGINT NULL,
    updated_by              BIGINT NULL
);

CREATE INDEX IF NOT EXISTS idx_comm_ann_org_published
    ON comm_announcements (organization_id, published_at DESC);

-- 5. Personal In-App Notification Inbox (HOT READ TABLE)
CREATE TABLE IF NOT EXISTS comm_user_notifications (
    id                      BIGSERIAL PRIMARY KEY,
    organization_id         BIGINT NOT NULL,
    recipient_user_id       BIGINT NOT NULL,
    source_type             VARCHAR(30) NOT NULL,            -- 'ANNOUNCEMENT' | 'SYSTEM_EVENT'
    source_id               BIGINT NULL,                     -- comm_announcements.id or triggering entity ID
    event_code              VARCHAR(100) NULL,               -- e.g., 'IAM_ROLE_ASSIGNED'
    title                   VARCHAR(200) NOT NULL,
    message                 TEXT NOT NULL,
    category                VARCHAR(40) NOT NULL,
    priority                VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    action_url              VARCHAR(500) NULL,
    is_read                 BOOLEAN NOT NULL DEFAULT FALSE,
    read_at                 TIMESTAMP WITH TIME ZONE NULL,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by              BIGINT NULL,
    updated_by              BIGINT NULL
);

-- Fast paginated inbox feed per user inside tenant
CREATE INDEX IF NOT EXISTS idx_comm_inbox_org_user_created
    ON comm_user_notifications (organization_id, recipient_user_id, created_at DESC);

-- Ultra-fast unread badge count & unread filter (Partial Index stays tiny in RAM!)
CREATE INDEX IF NOT EXISTS idx_comm_inbox_unread_partial
    ON comm_user_notifications (organization_id, recipient_user_id, created_at DESC)
    WHERE is_read = FALSE;

-- Deduplication guard for broadcast fan-out retries
CREATE UNIQUE INDEX IF NOT EXISTS uk_comm_inbox_announcement_dedup
    ON comm_user_notifications (organization_id, source_type, source_id, recipient_user_id)
    WHERE source_type = 'ANNOUNCEMENT' AND source_id IS NOT NULL;

-- 6. External Channel Delivery Logs (EMAIL now; WHATSAPP & SMS future)
CREATE TABLE IF NOT EXISTS comm_delivery_logs (
    id                      BIGSERIAL PRIMARY KEY,
    organization_id         BIGINT NOT NULL,
    source_type             VARCHAR(30) NOT NULL,            -- 'ANNOUNCEMENT' | 'SYSTEM_EVENT'
    source_id               BIGINT NULL,
    event_code              VARCHAR(100) NULL,
    recipient_user_id       BIGINT NULL,
    recipient_address       VARCHAR(200) NOT NULL,           -- Snapshot of email or E.164 phone at send time
    channel                 VARCHAR(30) NOT NULL,            -- 'EMAIL', 'WHATSAPP', 'SMS'
    status                  VARCHAR(30) NOT NULL DEFAULT 'QUEUED', -- 'QUEUED', 'SENT', 'FAILED', 'SKIPPED'
    provider_name           VARCHAR(50) NULL,                -- 'BREVO', 'SMTP', 'META_WHATSAPP', 'MSG91'
    provider_message_id     VARCHAR(150) NULL,
    error_message           TEXT NULL,
    attempt_count           INT NOT NULL DEFAULT 0,
    sent_at                 TIMESTAMP WITH TIME ZONE NULL,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by              BIGINT NULL,
    updated_by              BIGINT NULL
);

CREATE INDEX IF NOT EXISTS idx_comm_logs_org_created
    ON comm_delivery_logs (organization_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_comm_logs_org_source
    ON comm_delivery_logs (organization_id, source_type, source_id);

-- 7. Transactional Outbox Queue (Reliable Multi-Instance Async Dispatcher)
CREATE TABLE IF NOT EXISTS comm_outbox_jobs (
    id                      BIGSERIAL PRIMARY KEY,
    organization_id         BIGINT NOT NULL,
    job_type                VARCHAR(50) NOT NULL,            -- 'FANOUT_ANNOUNCEMENT' | 'DISPATCH_EXTERNAL'
    reference_id            BIGINT NULL,                     -- comm_announcements.id or comm_delivery_logs.id
    idempotency_key         VARCHAR(150) NOT NULL,
    payload_json            JSONB NOT NULL,
    status                  VARCHAR(30) NOT NULL DEFAULT 'PENDING', -- 'PENDING', 'PROCESSING', 'COMPLETED', 'DEAD_LETTER'
    attempt_count           INT NOT NULL DEFAULT 0,
    max_attempts            INT NOT NULL DEFAULT 3,
    next_retry_at           TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    locked_at               TIMESTAMP WITH TIME ZONE NULL,
    locked_by               VARCHAR(100) NULL,               -- Instance hostname/UUID
    last_error              TEXT NULL,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by              BIGINT NULL,
    updated_by              BIGINT NULL,
    CONSTRAINT uk_comm_outbox_org_idempotency UNIQUE (organization_id, idempotency_key)
);

-- Hot polling index (Partial index only holds active/pending rows — stays near-zero size!)
CREATE INDEX IF NOT EXISTS idx_comm_outbox_pending_poll
    ON comm_outbox_jobs (next_retry_at, organization_id, id)
    WHERE status = 'PENDING';

-- Fast stale-lock recovery index
CREATE INDEX IF NOT EXISTS idx_comm_outbox_processing_lock
    ON comm_outbox_jobs (locked_at)
    WHERE status = 'PROCESSING';
```

### 5.4 Data Hygiene & Storage Cost Control (Neon / RDS)
To keep Neon/PostgreSQL fast and storage bills minimal over years of school operation:
- **`comm_outbox_jobs` Cleanup:** Nightly scheduled job deletes `COMPLETED` outbox rows older than **7 days** (audit history permanently lives in `comm_delivery_logs` and `comm_announcements`).
- **`comm_user_notifications` Retention:** Soft-archive or prune `is_read = TRUE` notifications older than **180 days** (configurable later per plan).
- **Partial Indexes:** Both `idx_comm_inbox_unread_partial` and `idx_comm_outbox_pending_poll` index **only** unread/pending rows, keeping B-tree index footprint tiny in PostgreSQL shared buffers.

---

## 6. Modular Monolith Package Layout & Public Integration Contract

### 6.1 Backend Package Structure (`com.student.management.communication`)

```text
backend/src/main/java/com/student/management/communication/
├── api/                                # ONLY package external modules (iam, student, attendance...) may import!
│   ├── NotificationDispatchPort.java   # Public service interface to dispatch system events
│   ├── NotificationRequest.java        # Immutable DTO (organizationId, eventCode, audienceSpec, title, message, priority, syncExternal)
│   ├── AudienceSpec.java               # Extensible target descriptor (type + targetIds)
│   ├── AudienceTargetType.java         # ALL_TENANT_USERS, SCHOOL_GROUPS, ROLES, INDIVIDUAL_USERS (+ future STUDENT/PARENT targets)
│   ├── NotificationCategory.java       # GENERAL, ACADEMIC, STAFF, STUDENT_PARENT, IAM, URGENT
│   ├── NotificationChannel.java        # IN_APP, EMAIL, WHATSAPP, SMS
│   └── NotificationPriority.java       # NORMAL, IMPORTANT, URGENT
├── audience/                           # Strategy Pattern for pluggable audience resolvers
│   ├── AudienceResolver.java           # Interface: supports(AudienceTargetType) + resolve(orgId, targetIds)
│   ├── AudienceRecipient.java          # Resolved verified recipient (userId, fullName, email, phone)
│   └── IamAudienceResolver.java        # Phase 1: resolves via IAM memberships, school_groups, roles (strictly orgId-filtered)
├── channel/                            # Adapter Pattern for pluggable delivery channels
│   ├── NotificationChannelAdapter.java # Interface: channel() + send(DeliveryCommand)
│   └── EmailChannelAdapter.java        # v1: wraps existing EmailNotificationService (Brevo HTTPS / SMTP)
├── controller/
│   ├── InboxController.java            # Tier 1: Personal In-App Notification Bell & Inbox (active tenant members)
│   ├── AnnouncementController.java     # Tier 2 (@RequiresApplication("COMMUNICATION")): Broadcast Console
│   └── CommunicationSettingsController.java # Tier 2 (@RequiresApplication("COMMUNICATION")): Settings, Templates, Logs
├── dto/
│   ├── request/
│   └── response/
├── entity/                             # 7 entities extending TenantScopedEntity / BaseEntity
├── enums/
├── repository/                         # Every query explicitly requires Long organizationId
├── service/
│   ├── InboxService.java
│   ├── AnnouncementService.java
│   ├── CommunicationSettingsService.java
│   └── impl/
│       ├── NotificationDispatchServiceImpl.java  # Implements api.NotificationDispatchPort
│       ├── OutboxProcessorService.java           # Fast-path AFTER_COMMIT + @Scheduled SKIP LOCKED worker
│       └── TemplateRendererService.java          # Safe {{variable}} placeholder substitution (HTML-escaped for Email!)
└── config/
    └── CommunicationExecutorConfig.java          # Dedicated bounded communicationTaskExecutor
```

### 6.2 How IAM (Now) & Future Modules (Later) Plug In — Zero Coupling

Any module (`iam`, `student`, `attendance`, `fees`, `exams`) injects **only** `NotificationDispatchPort` from `communication.api`:

```java
// Example 1 (Phase 1 — Inside IAM RbacServiceImpl after assigning a role):
notificationDispatchPort.dispatch(NotificationRequest.builder()
        .organizationId(orgId)
        .eventCode("IAM_ROLE_ASSIGNED")
        .audience(AudienceSpec.individualUsers(List.of(targetUserId)))
        .category(NotificationCategory.IAM)
        .priority(NotificationPriority.IMPORTANT)
        .title("New Role Assigned")
        .message("You have been assigned the " + roleName + " role.")
        .actionUrl("/" + orgSlug + "/dashboard")
        .idempotencyKey("iam-role-" + membershipId + "-" + roleId + "-" + timestampMinute)
        .build());

// Example 2 (Future — Inside AttendanceServiceImpl when a student is marked absent):
notificationDispatchPort.dispatch(NotificationRequest.builder()
        .organizationId(orgId)
        .eventCode("ATTENDANCE_ABSENT")
        .audience(AudienceSpec.parentsOfStudent(studentId)) // Plugged in via ParentAudienceResolver!
        .category(NotificationCategory.STUDENT_PARENT)
        .priority(NotificationPriority.IMPORTANT)
        .title("Attendance Alert")
        .message(studentName + " was marked absent today (" + date + ").")
        .idempotencyKey("att-absent-" + studentId + "-" + date)
        .build());
```

**Notice how clean that is:**
- Attendance/IAM never knows whether Email, WhatsApp, or SMS is enabled—`NotificationDispatchServiceImpl` checks `comm_event_channel_rules` + `comm_tenant_settings` + `COMMUNICATION` tenant entitlement flag automatically!
- When you build Student Management later, you simply add one `StudentParentAudienceResolver` bean implementing `AudienceResolver`—zero changes to the Communication core engine.
- When you add WhatsApp later, you simply add one `WhatsAppChannelAdapter` bean implementing `NotificationChannelAdapter`—zero changes to announcements, outbox, or callers.

---

## 7. Security & Cost-Scaling Roadmap Summary

| Stage | Scale | Infrastructure Changes Needed | Code Changes Needed |
| :--- | :--- | :--- | :--- |
| **Stage 1 (Now — v1)** | 1–100 schools, < 50k external emails/mo | **$0 extra** (existing Neon/PostgreSQL + Brevo/SMTP + Java 21) | Build base `communication` module per this blueprint |
| **Stage 2 (Growth)** | 100–500 schools, high email volume + WhatsApp/SMS | Add **AWS SES** (much cheaper at scale: ~$0.10/1k emails) + Meta WhatsApp Cloud API / MSG91 | Plug in `SesEmailTransport`, `WhatsAppChannelAdapter`, `SmsChannelAdapter` (zero core rewrite) |
| **Stage 3 (Enterprise Scale)** | 500+ schools, bursty 100k+ msgs/hour | Introduce **AWS SQS** + **SSE** (optional Redis Pub/Sub for multi-pod live bell) | Swap `OutboxProcessorService` transport to SQS consumer (domain & APIs unchanged) |

---

### Next Step
Once you review and approve this Base Architecture & Database Schema, we will draft **`02_communication_api_contract.md`** defining all REST endpoints, request/response DTOs, RBAC guards, pagination, and frontend integration flows for `/{slug}/communication` and the Global Notification Bell.
