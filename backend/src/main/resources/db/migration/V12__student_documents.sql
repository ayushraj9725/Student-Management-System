ALTER TABLE sd_personal ADD COLUMN IF NOT EXISTS category_benefit_claimed BOOLEAN;
ALTER TABLE sd_document_type ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE sd_document_type ADD COLUMN IF NOT EXISTS condition_code VARCHAR(30);
ALTER TABLE sd_document_type ADD COLUMN IF NOT EXISTS student_photo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE sd_document_file ADD COLUMN IF NOT EXISTS status VARCHAR(10);
ALTER TABLE sd_document_file ADD COLUMN IF NOT EXISTS document_number VARCHAR(100);
ALTER TABLE sd_document_file ADD COLUMN IF NOT EXISTS issue_date DATE;
ALTER TABLE sd_document_file ADD COLUMN IF NOT EXISTS expiry_date DATE;
ALTER TABLE sd_document_file ADD COLUMN IF NOT EXISTS reviewed_by BIGINT;
ALTER TABLE sd_document_file ADD COLUMN IF NOT EXISTS reviewed_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE sd_document_file ADD COLUMN IF NOT EXISTS rejection_reason VARCHAR(500);
CREATE INDEX IF NOT EXISTS ix_sd_file_school ON sd_document_file(organization_id, student_document_id, id);
CREATE INDEX IF NOT EXISTS ix_sd_access_grant ON sd_access_log(organization_id, field_code, accessed_at);

CREATE TABLE IF NOT EXISTS sd_document_policy (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL UNIQUE,
    separate_reviewer BOOLEAN NOT NULL DEFAULT FALSE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT
);

INSERT INTO sd_document_policy (organization_id)
SELECT o.id FROM organizations o
WHERE NOT EXISTS (SELECT 1 FROM sd_document_policy p WHERE p.organization_id = o.id);

INSERT INTO sd_document_type (organization_id, name, requirement, sensitive, sort_order, condition_code, student_photo)
SELECT p.organization_id, d.label, d.rule, d.private_file, d.position_no, d.condition_code, d.position_no = 1
FROM sd_document_policy p CROSS JOIN (VALUES
    ('Photo', 'M', FALSE, 1, NULL),
    ('Birth certificate', 'M', FALSE, 2, NULL),
    ('Transfer certificate', 'C', FALSE, 3, 'PREVIOUS_SCHOOL'),
    ('Previous marksheet', 'O', FALSE, 4, NULL),
    ('Address proof', 'O', FALSE, 5, NULL),
    ('Parent ID proof', 'O', TRUE, 6, NULL),
    ('Category certificate', 'C', FALSE, 7, 'CATEGORY_BENEFIT')
) AS d(label, rule, private_file, position_no, condition_code)
WHERE NOT EXISTS (SELECT 1 FROM sd_document_type t WHERE t.organization_id = p.organization_id);
