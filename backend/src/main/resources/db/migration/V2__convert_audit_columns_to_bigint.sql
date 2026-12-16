-- ===================================================================
-- V2: Safely convert legacy VARCHAR/UUID audit columns (created_by, updated_by)
--     to BIGINT across all public tables to match BaseEntity (Long).
--     Idempotent: skips columns that are already BIGINT.
-- ===================================================================

DO $$
DECLARE
    rec RECORD;
BEGIN
    FOR rec IN
        SELECT table_name, column_name, data_type
        FROM information_schema.columns
        WHERE table_schema = 'public'
          AND column_name IN ('created_by', 'updated_by')
          AND data_type <> 'bigint'
    LOOP
        EXECUTE format(
            'ALTER TABLE %I ALTER COLUMN %I TYPE BIGINT USING (CASE WHEN %I::text ~ ''^[0-9]+$'' THEN %I::text::bigint ELSE NULL END)',
            rec.table_name,
            rec.column_name,
            rec.column_name,
            rec.column_name
        );
    END LOOP;
END $$;
