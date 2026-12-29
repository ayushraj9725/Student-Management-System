CREATE TABLE IF NOT EXISTS sd_entry_draft (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    owner_id BIGINT NOT NULL REFERENCES users(id),
    reference UUID NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    payload VARCHAR(100000),
    attachments VARCHAR(100000),
    student_id BIGINT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE,
    created_by BIGINT,
    updated_by BIGINT,
    UNIQUE (organization_id, owner_id, reference)
);
CREATE INDEX IF NOT EXISTS ix_sd_entry_owner ON sd_entry_draft (organization_id, owner_id, student_id, updated_at DESC);
