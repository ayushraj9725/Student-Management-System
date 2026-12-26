ALTER TABLE sd_parent DROP CONSTRAINT ck_sd_parent_relationship;
ALTER TABLE sd_parent ALTER COLUMN relationship TYPE VARCHAR(20);
ALTER TABLE sd_parent ADD CONSTRAINT ck_sd_parent_relationship CHECK (relationship IN (
    'FATHER', 'MOTHER', 'BROTHER', 'SISTER', 'GRANDFATHER', 'GRANDMOTHER',
    'UNCLE', 'AUNT', 'LEGAL_GUARDIAN', 'OTHER'
));
