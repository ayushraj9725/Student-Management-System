ALTER TABLE sd_custom_field ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE sd_lookup_value ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE sd_custom_field ADD COLUMN IF NOT EXISTS active_slot INTEGER;

UPDATE sd_custom_field f SET active_slot = (
    SELECT count(*) FROM sd_custom_field prior_field
    WHERE prior_field.organization_id = f.organization_id AND NOT prior_field.retired AND prior_field.id <= f.id
) WHERE NOT f.retired AND f.active_slot IS NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_sd_custom_field_slot ON sd_custom_field(organization_id, active_slot);
ALTER TABLE sd_custom_field DROP CONSTRAINT IF EXISTS ck_sd_field_slot;
ALTER TABLE sd_custom_field ADD CONSTRAINT ck_sd_field_slot CHECK (
    (retired AND active_slot IS NULL) OR (NOT retired AND active_slot IS NOT NULL AND active_slot BETWEEN 1 AND 20)
);
