-- Unify the icon background color in every application table.
BEGIN;
DO $$
DECLARE
    target RECORD;
BEGIN
    FOR target IN
        SELECT c.table_schema, c.table_name, c.column_name
        FROM information_schema.columns c
        JOIN information_schema.tables t USING (table_schema, table_name)
        WHERE c.table_schema = 'public'
          AND t.table_type = 'BASE TABLE'
          AND c.column_name IN ('icon_bg_color', 'category_icon_bg_color')
    LOOP
        EXECUTE format('ALTER TABLE %I.%I ALTER COLUMN %I SET DEFAULT %L',
            target.table_schema, target.table_name, target.column_name, '#FFF1F2');
        EXECUTE format('UPDATE %I.%I SET %I = %L WHERE %I IS DISTINCT FROM %L',
            target.table_schema, target.table_name, target.column_name, '#FFF1F2',
            target.column_name, '#FFF1F2');
    END LOOP;
END;
$$;
COMMIT;
