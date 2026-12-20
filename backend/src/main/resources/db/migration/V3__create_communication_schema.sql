-- ============================================================================
-- V3: Communication & Notification Management Schema (module.communication)
-- Strict multi-tenant isolation (organization_id) with zero cross-module FKs.
-- Uses TEXT for JSON payloads for seamless Hibernate validate & H2 portability.
-- ============================================================================

-- 1. Per-Tenant Communication Settings (1 row per school)
CREATE TABLE IF NOT EXISTS comm_tenant_settings (
    id                      BIGSERIAL PRIMARY KEY,
    organization_id         BIGINT NOT NULL,
    sender_display_name     VARCHAR(150) NOT NULL,
    reply_to_email          VARCHAR(150) NULL,
    email_sync_enabled      BOOLEAN NOT NULL DEFAULT TRUE,
    whatsapp_sync_enabled   BOOLEAN NOT NULL DEFAULT FALSE,
    sms_sync_enabled        BOOLEAN NOT NULL DEFAULT FALSE,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP WITH TIME ZONE NULL,
    created_by              BIGINT NULL,
    updated_by              BIGINT NULL,
    CONSTRAINT uk_comm_settings_org UNIQUE (organization_id)
);

-- 2. Message Templates (organization_id IS NULL => Platform Default; non-NULL => Tenant Override)
CREATE TABLE IF NOT EXISTS comm_templates (
    id                      BIGSERIAL PRIMARY KEY,
    organization_id         BIGINT NULL,
    template_key            VARCHAR(100) NOT NULL,
    channel                 VARCHAR(30) NOT NULL,
    subject_template        VARCHAR(255) NULL,
    body_template           TEXT NOT NULL,
    external_template_id    VARCHAR(150) NULL,
    is_active               BOOLEAN NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP WITH TIME ZONE NULL,
    created_by              BIGINT NULL,
    updated_by              BIGINT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_comm_tpl_org_key_channel
    ON comm_templates (COALESCE(organization_id, 0), template_key, channel);

-- 3. Tenant Event-to-Channel Sync Matrix
CREATE TABLE IF NOT EXISTS comm_event_channel_rules (
    id                      BIGSERIAL PRIMARY KEY,
    organization_id         BIGINT NOT NULL,
    event_code              VARCHAR(100) NOT NULL,
    in_app_enabled          BOOLEAN NOT NULL DEFAULT TRUE,
    email_enabled           BOOLEAN NOT NULL DEFAULT FALSE,
    whatsapp_enabled        BOOLEAN NOT NULL DEFAULT FALSE,
    sms_enabled             BOOLEAN NOT NULL DEFAULT FALSE,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP WITH TIME ZONE NULL,
    created_by              BIGINT NULL,
    updated_by              BIGINT NULL,
    CONSTRAINT uk_comm_rule_org_event UNIQUE (organization_id, event_code)
);

-- 4. Human-Authored Announcements & Circulars (/{slug}/communication)
CREATE TABLE IF NOT EXISTS comm_announcements (
    id                      BIGSERIAL PRIMARY KEY,
    organization_id         BIGINT NOT NULL,
    title                   VARCHAR(200) NOT NULL,
    message                 TEXT NOT NULL,
    category                VARCHAR(40) NOT NULL,
    priority                VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    action_url              VARCHAR(500) NULL,
    audience_type           VARCHAR(50) NOT NULL,
    audience_targets_json   TEXT NOT NULL DEFAULT '[]',
    channels_json           TEXT NOT NULL DEFAULT '["IN_APP"]',
    total_recipients        INT NOT NULL DEFAULT 0,
    status                  VARCHAR(30) NOT NULL DEFAULT 'PROCESSING',
    published_by            BIGINT NOT NULL,
    published_at            TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP WITH TIME ZONE NULL,
    created_by              BIGINT NULL,
    updated_by              BIGINT NULL
);

CREATE INDEX IF NOT EXISTS idx_comm_ann_org_published
    ON comm_announcements (organization_id, published_at DESC);

-- 5. Personal In-App Notification Inbox (Hot Read Table)
CREATE TABLE IF NOT EXISTS comm_user_notifications (
    id                      BIGSERIAL PRIMARY KEY,
    organization_id         BIGINT NOT NULL,
    recipient_user_id       BIGINT NOT NULL,
    source_type             VARCHAR(30) NOT NULL,
    source_id               BIGINT NULL,
    event_code              VARCHAR(100) NULL,
    title                   VARCHAR(200) NOT NULL,
    message                 TEXT NOT NULL,
    category                VARCHAR(40) NOT NULL,
    priority                VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    action_url              VARCHAR(500) NULL,
    is_read                 BOOLEAN NOT NULL DEFAULT FALSE,
    read_at                 TIMESTAMP WITH TIME ZONE NULL,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP WITH TIME ZONE NULL,
    created_by              BIGINT NULL,
    updated_by              BIGINT NULL
);

CREATE INDEX IF NOT EXISTS idx_comm_inbox_org_user_created
    ON comm_user_notifications (organization_id, recipient_user_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_comm_inbox_unread_partial
    ON comm_user_notifications (organization_id, recipient_user_id, created_at DESC)
    WHERE is_read = FALSE;

CREATE UNIQUE INDEX IF NOT EXISTS uk_comm_inbox_announcement_dedup
    ON comm_user_notifications (organization_id, source_type, source_id, recipient_user_id)
    WHERE source_type = 'ANNOUNCEMENT' AND source_id IS NOT NULL;

-- 6. External Channel Delivery Logs (EMAIL now; WHATSAPP & SMS future)
CREATE TABLE IF NOT EXISTS comm_delivery_logs (
    id                      BIGSERIAL PRIMARY KEY,
    organization_id         BIGINT NOT NULL,
    source_type             VARCHAR(30) NOT NULL,
    source_id               BIGINT NULL,
    event_code              VARCHAR(100) NULL,
    recipient_user_id       BIGINT NULL,
    recipient_address       VARCHAR(200) NOT NULL,
    channel                 VARCHAR(30) NOT NULL,
    status                  VARCHAR(30) NOT NULL DEFAULT 'QUEUED',
    provider_name           VARCHAR(50) NULL,
    provider_message_id     VARCHAR(150) NULL,
    error_message           TEXT NULL,
    attempt_count           INT NOT NULL DEFAULT 0,
    sent_at                 TIMESTAMP WITH TIME ZONE NULL,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP WITH TIME ZONE NULL,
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
    job_type                VARCHAR(50) NOT NULL,
    reference_id            BIGINT NULL,
    idempotency_key         VARCHAR(150) NOT NULL,
    payload_json            TEXT NOT NULL,
    status                  VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    attempt_count           INT NOT NULL DEFAULT 0,
    max_attempts            INT NOT NULL DEFAULT 3,
    next_retry_at           TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    locked_at               TIMESTAMP WITH TIME ZONE NULL,
    locked_by               VARCHAR(100) NULL,
    last_error              TEXT NULL,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP WITH TIME ZONE NULL,
    created_by              BIGINT NULL,
    updated_by              BIGINT NULL,
    CONSTRAINT uk_comm_outbox_org_idempotency UNIQUE (organization_id, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_comm_outbox_pending_poll
    ON comm_outbox_jobs (next_retry_at, organization_id, id)
    WHERE status = 'PENDING';

CREATE INDEX IF NOT EXISTS idx_comm_outbox_processing_lock
    ON comm_outbox_jobs (locked_at)
    WHERE status = 'PROCESSING';
