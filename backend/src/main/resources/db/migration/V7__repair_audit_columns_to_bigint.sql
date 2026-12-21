-- ===================================================================
-- V7: Repair audit columns (created_by, updated_by) that drifted back to VARCHAR/UUID.
--     V2 converted them to BIGINT, but the local-development bootstrap script (schema.sql) used to
--     turn them into VARCHAR again whenever it ran against a shared database, which makes
--     Hibernate schema validation fail at startup ("found varchar, expecting bigint").
--     Idempotent: only touches columns that are not BIGINT yet. A NOT NULL column keeps a value
--     (0 when the old text is not numeric) so the conversion can never violate its constraint.
-- ===================================================================

DO $$
DECLARE
    rec RECORD;
    converted TEXT;
BEGIN
    FOR rec IN
        SELECT table_name, column_name, is_nullable
        FROM information_schema.columns
        WHERE table_schema = 'public'
          AND column_name IN ('created_by', 'updated_by')
          AND data_type <> 'bigint'
    LOOP
        converted := format('CASE WHEN %I::text ~ ''^[0-9]+$'' THEN %I::text::bigint ELSE NULL END',
                            rec.column_name, rec.column_name);
        IF rec.is_nullable = 'NO' THEN
            converted := 'COALESCE(' || converted || ', 0)';
        END IF;
        EXECUTE format('ALTER TABLE %I ALTER COLUMN %I TYPE BIGINT USING (%s)',
                       rec.table_name, rec.column_name, converted);
    END LOOP;
END $$;
