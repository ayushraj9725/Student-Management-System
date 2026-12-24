-- ===================================================================
-- Flyway callback: runs after every successful migrate, including a start with nothing to migrate.
--
-- Local development and the deployed servers can share one database. The local bootstrap script
-- (schema.sql) and older code paths have turned created_by / updated_by into VARCHAR/UUID again,
-- which makes Hibernate schema validation (ddl-auto=validate) refuse to boot the deployed server
-- ("found varchar, expecting bigint"). This keeps every audit column BIGINT before Hibernate
-- validates, so a stray local run can no longer take a deployed server down.
--
-- Idempotent: only columns that are not BIGINT are touched, and a start with nothing to repair
-- changes nothing. Numeric text is kept; anything else becomes NULL (0 for NOT NULL columns).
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
