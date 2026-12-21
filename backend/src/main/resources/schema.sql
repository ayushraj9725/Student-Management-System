-- ==========================================================
-- Student Management System - PostgreSQL Schema
-- Database Name: school-management-db (Neon Cloud / PostgreSQL)
-- ==========================================================

-- ----------------------------------------------------------
-- 1. Platform & Tenant Management Context (module.platform)
-- ----------------------------------------------------------
CREATE TABLE IF NOT EXISTS subscription_plans (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE,          -- 'FREE', 'STANDARD', 'ENTERPRISE'
    max_students INT NOT NULL DEFAULT 100,
    max_staff INT NOT NULL DEFAULT 10,
    price_cents INT NOT NULL DEFAULT 0,
    features_json TEXT,                         -- JSON array of enabled feature keys
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    updated_by BIGINT NULL
);

CREATE TABLE IF NOT EXISTS organizations (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    slug VARCHAR(100) NOT NULL UNIQUE,          -- School identifier (e.g. 'delhi-public-school')
    plan_id BIGINT NOT NULL REFERENCES subscription_plans(id),
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE', -- 'ACTIVE', 'SUSPENDED', 'INACTIVE'
    contact_email VARCHAR(150) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    updated_by BIGINT NULL
);

-- ----------------------------------------------------------
-- 2. Identity & Access Management Context (module.iam)
-- ----------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(100) NOT NULL UNIQUE,
    email VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    is_super_admin BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS refresh_tokens (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash VARCHAR(255) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    is_revoked BOOLEAN DEFAULT FALSE,
    revoked_at TIMESTAMP WITH TIME ZONE NULL,
    replaced_by_token VARCHAR(255) NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    updated_by BIGINT NULL
);

CREATE TABLE IF NOT EXISTS otp_verifications (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(150) NOT NULL,
    otp_code VARCHAR(10) NOT NULL,
    purpose VARCHAR(50) NOT NULL,                -- 'SUPER_ADMIN_LOGIN', 'CLIENT_ONBOARDING'
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL, -- 5-minute validity
    attempt_count INT DEFAULT 0,
    is_verified BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS memberships (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING_APPROVAL', -- 'PENDING_APPROVAL', 'ACTIVE', 'SUSPENDED'
    approved_by BIGINT NULL,
    approved_at TIMESTAMP WITH TIME ZONE NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_org UNIQUE (user_id, organization_id)
);

CREATE TABLE IF NOT EXISTS school_groups (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL,                  -- 'Science Department', 'Admin Staff'
    description TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_org_group_name UNIQUE (organization_id, name)
);

CREATE TABLE IF NOT EXISTS membership_group_mapping (
    membership_id BIGINT NOT NULL REFERENCES memberships(id) ON DELETE CASCADE,
    group_id BIGINT NOT NULL REFERENCES school_groups(id) ON DELETE CASCADE,
    PRIMARY KEY (membership_id, group_id)
);

CREATE TABLE IF NOT EXISTS roles (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NULL REFERENCES organizations(id) ON DELETE CASCADE, -- NULL for system templates
    name VARCHAR(100) NOT NULL,                  -- 'SCHOOL_ADMIN', 'TEACHER', 'REGISTRAR'
    description TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS permissions (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(100) NOT NULL UNIQUE,           -- 'student:create', 'student:read', 'rbac:manage'
    description VARCHAR(255) NOT NULL
);

CREATE TABLE IF NOT EXISTS role_permissions (
    role_id BIGINT NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    permission_id BIGINT NOT NULL REFERENCES permissions(id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);

CREATE TABLE IF NOT EXISTS group_role_mapping (
    group_id BIGINT NOT NULL REFERENCES school_groups(id) ON DELETE CASCADE,
    role_id BIGINT NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    PRIMARY KEY (group_id, role_id)
);

CREATE TABLE IF NOT EXISTS member_role_mapping (
    membership_id BIGINT NOT NULL REFERENCES memberships(id) ON DELETE CASCADE,
    role_id BIGINT NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    PRIMARY KEY (membership_id, role_id)
);

-- ----------------------------------------------------------
-- 3. Academic Core Context (module.academic) - Loosely Coupled
-- ----------------------------------------------------------
-- Stored with scalar organization_id to allow clean physical DB separation in future
CREATE TABLE IF NOT EXISTS students (
    id BIGINT NOT NULL PRIMARY KEY,
    organization_id BIGINT NOT NULL DEFAULT 1,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(100) NULL,
    course VARCHAR(100) NOT NULL,
    semester INT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_student_org ON students(organization_id);

CREATE TABLE IF NOT EXISTS courses (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL DEFAULT 1,
    name VARCHAR(100) NOT NULL,
    code VARCHAR(30) NOT NULL,
    description TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_course_org ON courses(organization_id);

-- ----------------------------------------------------------
-- 4. Enterprise Audit Column Idempotent Migration
-- ----------------------------------------------------------
ALTER TABLE subscription_plans ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE subscription_plans ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE subscription_plans ADD COLUMN IF NOT EXISTS created_by BIGINT NULL;
ALTER TABLE subscription_plans ADD COLUMN IF NOT EXISTS updated_by BIGINT NULL;
ALTER TABLE subscription_plans ALTER COLUMN created_by TYPE BIGINT USING (CASE WHEN created_by::text ~ '^[0-9]+$' THEN created_by::text::bigint ELSE NULL END);
ALTER TABLE subscription_plans ALTER COLUMN updated_by TYPE BIGINT USING (CASE WHEN updated_by::text ~ '^[0-9]+$' THEN updated_by::text::bigint ELSE NULL END);

ALTER TABLE organizations ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE organizations ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE organizations ADD COLUMN IF NOT EXISTS created_by BIGINT NULL;
ALTER TABLE organizations ADD COLUMN IF NOT EXISTS updated_by BIGINT NULL;
ALTER TABLE organizations ALTER COLUMN created_by TYPE BIGINT USING (CASE WHEN created_by::text ~ '^[0-9]+$' THEN created_by::text::bigint ELSE NULL END);
ALTER TABLE organizations ALTER COLUMN updated_by TYPE BIGINT USING (CASE WHEN updated_by::text ~ '^[0-9]+$' THEN updated_by::text::bigint ELSE NULL END);

ALTER TABLE memberships ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE memberships ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE memberships ADD COLUMN IF NOT EXISTS created_by BIGINT NULL;
ALTER TABLE memberships ADD COLUMN IF NOT EXISTS updated_by BIGINT NULL;
ALTER TABLE memberships ALTER COLUMN created_by TYPE BIGINT USING (CASE WHEN created_by::text ~ '^[0-9]+$' THEN created_by::text::bigint ELSE NULL END);
ALTER TABLE memberships ALTER COLUMN updated_by TYPE BIGINT USING (CASE WHEN updated_by::text ~ '^[0-9]+$' THEN updated_by::text::bigint ELSE NULL END);

ALTER TABLE school_groups ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE school_groups ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE school_groups ADD COLUMN IF NOT EXISTS created_by BIGINT NULL;
ALTER TABLE school_groups ADD COLUMN IF NOT EXISTS updated_by BIGINT NULL;
ALTER TABLE school_groups ALTER COLUMN created_by TYPE BIGINT USING (CASE WHEN created_by::text ~ '^[0-9]+$' THEN created_by::text::bigint ELSE NULL END);
ALTER TABLE school_groups ALTER COLUMN updated_by TYPE BIGINT USING (CASE WHEN updated_by::text ~ '^[0-9]+$' THEN updated_by::text::bigint ELSE NULL END);

ALTER TABLE roles ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE roles ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE roles ADD COLUMN IF NOT EXISTS created_by BIGINT NULL;
ALTER TABLE roles ADD COLUMN IF NOT EXISTS updated_by BIGINT NULL;
ALTER TABLE roles ALTER COLUMN created_by TYPE BIGINT USING (CASE WHEN created_by::text ~ '^[0-9]+$' THEN created_by::text::bigint ELSE NULL END);
ALTER TABLE roles ALTER COLUMN updated_by TYPE BIGINT USING (CASE WHEN updated_by::text ~ '^[0-9]+$' THEN updated_by::text::bigint ELSE NULL END);

ALTER TABLE permissions ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE permissions ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE permissions ADD COLUMN IF NOT EXISTS created_by BIGINT NULL;
ALTER TABLE permissions ADD COLUMN IF NOT EXISTS updated_by BIGINT NULL;
ALTER TABLE permissions ALTER COLUMN created_by TYPE BIGINT USING (CASE WHEN created_by::text ~ '^[0-9]+$' THEN created_by::text::bigint ELSE NULL END);
ALTER TABLE permissions ALTER COLUMN updated_by TYPE BIGINT USING (CASE WHEN updated_by::text ~ '^[0-9]+$' THEN updated_by::text::bigint ELSE NULL END);

ALTER TABLE role_permissions ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE role_permissions ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE role_permissions ADD COLUMN IF NOT EXISTS created_by BIGINT NULL;
ALTER TABLE role_permissions ADD COLUMN IF NOT EXISTS updated_by BIGINT NULL;
ALTER TABLE role_permissions ALTER COLUMN created_by TYPE BIGINT USING (CASE WHEN created_by::text ~ '^[0-9]+$' THEN created_by::text::bigint ELSE NULL END);
ALTER TABLE role_permissions ALTER COLUMN updated_by TYPE BIGINT USING (CASE WHEN updated_by::text ~ '^[0-9]+$' THEN updated_by::text::bigint ELSE NULL END);

ALTER TABLE group_role_mapping ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE group_role_mapping ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE group_role_mapping ADD COLUMN IF NOT EXISTS created_by BIGINT NULL;
ALTER TABLE group_role_mapping ADD COLUMN IF NOT EXISTS updated_by BIGINT NULL;
ALTER TABLE group_role_mapping ALTER COLUMN created_by TYPE BIGINT USING (CASE WHEN created_by::text ~ '^[0-9]+$' THEN created_by::text::bigint ELSE NULL END);
ALTER TABLE group_role_mapping ALTER COLUMN updated_by TYPE BIGINT USING (CASE WHEN updated_by::text ~ '^[0-9]+$' THEN updated_by::text::bigint ELSE NULL END);

ALTER TABLE member_role_mapping ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE member_role_mapping ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE member_role_mapping ADD COLUMN IF NOT EXISTS created_by BIGINT NULL;
ALTER TABLE member_role_mapping ADD COLUMN IF NOT EXISTS updated_by BIGINT NULL;
ALTER TABLE member_role_mapping ALTER COLUMN created_by TYPE BIGINT USING (CASE WHEN created_by::text ~ '^[0-9]+$' THEN created_by::text::bigint ELSE NULL END);
ALTER TABLE member_role_mapping ALTER COLUMN updated_by TYPE BIGINT USING (CASE WHEN updated_by::text ~ '^[0-9]+$' THEN updated_by::text::bigint ELSE NULL END);

ALTER TABLE membership_group_mapping ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE membership_group_mapping ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE membership_group_mapping ADD COLUMN IF NOT EXISTS created_by BIGINT NULL;
ALTER TABLE membership_group_mapping ADD COLUMN IF NOT EXISTS updated_by BIGINT NULL;
ALTER TABLE membership_group_mapping ALTER COLUMN created_by TYPE BIGINT USING (CASE WHEN created_by::text ~ '^[0-9]+$' THEN created_by::text::bigint ELSE NULL END);
ALTER TABLE membership_group_mapping ALTER COLUMN updated_by TYPE BIGINT USING (CASE WHEN updated_by::text ~ '^[0-9]+$' THEN updated_by::text::bigint ELSE NULL END);

ALTER TABLE users ADD COLUMN IF NOT EXISTS email VARCHAR(150);
ALTER TABLE users ADD COLUMN IF NOT EXISTS is_super_admin BOOLEAN DEFAULT FALSE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS role VARCHAR(50) DEFAULT 'ADMIN';
ALTER TABLE users ADD COLUMN IF NOT EXISTS password VARCHAR(255);
ALTER TABLE users ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE users ADD COLUMN IF NOT EXISTS created_by BIGINT NULL;
ALTER TABLE users ADD COLUMN IF NOT EXISTS updated_by BIGINT NULL;
ALTER TABLE users ALTER COLUMN created_by TYPE BIGINT USING (CASE WHEN created_by::text ~ '^[0-9]+$' THEN created_by::text::bigint ELSE NULL END);
ALTER TABLE users ALTER COLUMN updated_by TYPE BIGINT USING (CASE WHEN updated_by::text ~ '^[0-9]+$' THEN updated_by::text::bigint ELSE NULL END);

-- Migration: Add token rotation leeway and security revocation tracking to refresh_tokens
ALTER TABLE refresh_tokens ADD COLUMN IF NOT EXISTS is_revoked BOOLEAN DEFAULT FALSE;
ALTER TABLE refresh_tokens ADD COLUMN IF NOT EXISTS revoked_at TIMESTAMP WITH TIME ZONE NULL;
ALTER TABLE refresh_tokens ADD COLUMN IF NOT EXISTS replaced_by_token VARCHAR(255) NULL;
ALTER TABLE refresh_tokens ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE refresh_tokens ADD COLUMN IF NOT EXISTS created_by BIGINT NULL;
ALTER TABLE refresh_tokens ADD COLUMN IF NOT EXISTS updated_by BIGINT NULL;
ALTER TABLE refresh_tokens ALTER COLUMN created_by TYPE BIGINT USING (CASE WHEN created_by::text ~ '^[0-9]+$' THEN created_by::text::bigint ELSE NULL END);
ALTER TABLE refresh_tokens ALTER COLUMN updated_by TYPE BIGINT USING (CASE WHEN updated_by::text ~ '^[0-9]+$' THEN updated_by::text::bigint ELSE NULL END);

-- Migration: Platform Operator Invitations (For team delegation & invitations)
CREATE TABLE IF NOT EXISTS platform_operator_invitations (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(150) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    role VARCHAR(50) NOT NULL,
    token_hash VARCHAR(255) NOT NULL UNIQUE,
    status VARCHAR(30) NOT NULL DEFAULT 'INVITED',
    phone_number VARCHAR(20),
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    accepted_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE,
    updated_by BIGINT
);
CREATE INDEX IF NOT EXISTS idx_operator_invitations_token ON platform_operator_invitations(token_hash);
CREATE INDEX IF NOT EXISTS idx_operator_invitations_email ON platform_operator_invitations(email);


-- Migration: Organization enabled applications catalog mapping
CREATE TABLE IF NOT EXISTS organization_enabled_applications (
    organization_id BIGINT NOT NULL,
    application_code VARCHAR(60) NOT NULL,
    PRIMARY KEY (organization_id, application_code),
    CONSTRAINT fk_org_enabled_apps FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE
);

-- Communication & Notification Management (V3)
CREATE TABLE IF NOT EXISTS comm_tenant_settings (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    sender_display_name VARCHAR(150) NOT NULL,
    reply_to_email VARCHAR(150) NULL,
    email_sync_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    whatsapp_sync_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    sms_sync_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NULL,
    created_by BIGINT NULL,
    updated_by BIGINT NULL,
    CONSTRAINT uk_comm_settings_org UNIQUE (organization_id)
);

CREATE TABLE IF NOT EXISTS comm_templates (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NULL,
    template_key VARCHAR(100) NOT NULL,
    channel VARCHAR(30) NOT NULL,
    subject_template VARCHAR(255) NULL,
    body_template TEXT NOT NULL,
    external_template_id VARCHAR(150) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NULL,
    created_by BIGINT NULL,
    updated_by BIGINT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_comm_tpl_org_key_channel
    ON comm_templates (COALESCE(organization_id, 0), template_key, channel);

CREATE TABLE IF NOT EXISTS comm_event_channel_rules (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    event_code VARCHAR(100) NOT NULL,
    in_app_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    email_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    whatsapp_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    sms_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NULL,
    created_by BIGINT NULL,
    updated_by BIGINT NULL,
    CONSTRAINT uk_comm_rule_org_event UNIQUE (organization_id, event_code)
);

CREATE TABLE IF NOT EXISTS comm_announcements (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    message TEXT NOT NULL,
    category VARCHAR(40) NOT NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    action_url VARCHAR(500) NULL,
    audience_type VARCHAR(50) NOT NULL,
    audience_targets_json TEXT NOT NULL DEFAULT '[]',
    channels_json TEXT NOT NULL DEFAULT '["IN_APP"]',
    total_recipients INT NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL DEFAULT 'PROCESSING',
    published_by BIGINT NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NULL,
    created_by BIGINT NULL,
    updated_by BIGINT NULL
);
CREATE INDEX IF NOT EXISTS idx_comm_ann_org_published
    ON comm_announcements (organization_id, published_at DESC);

CREATE TABLE IF NOT EXISTS comm_user_notifications (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    recipient_user_id BIGINT NOT NULL,
    source_type VARCHAR(30) NOT NULL,
    source_id BIGINT NULL,
    event_code VARCHAR(100) NULL,
    title VARCHAR(200) NOT NULL,
    message TEXT NOT NULL,
    category VARCHAR(40) NOT NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    action_url VARCHAR(500) NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    read_at TIMESTAMP WITH TIME ZONE NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NULL,
    created_by BIGINT NULL,
    updated_by BIGINT NULL
);
CREATE INDEX IF NOT EXISTS idx_comm_inbox_org_user_created
    ON comm_user_notifications (organization_id, recipient_user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_comm_inbox_unread_partial
    ON comm_user_notifications (organization_id, recipient_user_id, created_at DESC)
    WHERE is_read = FALSE;
DROP INDEX IF EXISTS uk_comm_inbox_announcement_dedup;
CREATE UNIQUE INDEX IF NOT EXISTS uk_comm_inbox_source_dedup
    ON comm_user_notifications (organization_id, source_type, source_id, recipient_user_id)
    WHERE source_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_comm_inbox_read_cleanup
    ON comm_user_notifications (created_at)
    WHERE is_read = TRUE;

CREATE TABLE IF NOT EXISTS comm_delivery_logs (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    source_type VARCHAR(30) NOT NULL,
    source_id BIGINT NULL,
    event_code VARCHAR(100) NULL,
    recipient_user_id BIGINT NULL,
    recipient_address VARCHAR(200) NOT NULL,
    channel VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'QUEUED',
    provider_name VARCHAR(50) NULL,
    provider_message_id VARCHAR(150) NULL,
    error_message TEXT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    sent_at TIMESTAMP WITH TIME ZONE NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NULL,
    created_by BIGINT NULL,
    updated_by BIGINT NULL
);
CREATE INDEX IF NOT EXISTS idx_comm_logs_org_created
    ON comm_delivery_logs (organization_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_comm_logs_org_source
    ON comm_delivery_logs (organization_id, source_type, source_id);

CREATE TABLE IF NOT EXISTS comm_outbox_jobs (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL,
    job_type VARCHAR(50) NOT NULL,
    reference_id BIGINT NULL,
    idempotency_key VARCHAR(150) NOT NULL,
    payload_json TEXT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    next_retry_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    locked_at TIMESTAMP WITH TIME ZONE NULL,
    locked_by VARCHAR(100) NULL,
    last_error TEXT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NULL,
    created_by BIGINT NULL,
    updated_by BIGINT NULL,
    CONSTRAINT uk_comm_outbox_org_idempotency UNIQUE (organization_id, idempotency_key)
);
CREATE INDEX IF NOT EXISTS idx_comm_outbox_pending_poll
    ON comm_outbox_jobs (next_retry_at, organization_id, id)
    WHERE status = 'PENDING';
CREATE INDEX IF NOT EXISTS idx_comm_outbox_processing_lock
    ON comm_outbox_jobs (locked_at)
    WHERE status = 'PROCESSING';
CREATE UNIQUE INDEX IF NOT EXISTS uk_comm_logs_source_dedup
    ON comm_delivery_logs (organization_id, source_type, source_id, channel, recipient_user_id)
    WHERE source_id IS NOT NULL AND recipient_user_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_comm_outbox_finished_cleanup
    ON comm_outbox_jobs (updated_at)
    WHERE status = 'COMPLETED';
CREATE INDEX IF NOT EXISTS idx_comm_logs_retention
    ON comm_delivery_logs (created_at)
    WHERE status <> 'QUEUED';
