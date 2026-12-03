-- 将所有业务表的图标背景色统一为 #E6F0EC，保留前景色。
BEGIN;

DO $$
DECLARE
    target RECORD;
    affected BIGINT;
BEGIN
    FOR target IN
        SELECT c.table_schema, c.table_name, c.column_name
        FROM information_schema.columns c
        JOIN information_schema.tables t USING (table_schema, table_name)
        WHERE c.table_schema NOT IN ('pg_catalog', 'information_schema')
          AND c.table_schema NOT LIKE 'pg_%'
          AND t.table_type = 'BASE TABLE'
          AND (
              c.column_name IN ('icon_bg_color', 'category_icon_bg_color')
              OR col_description(
                  format('%I.%I', c.table_schema, c.table_name)::regclass,
                  c.ordinal_position
              ) ~ '图标.*(背景|底色)'
          )
    LOOP
        EXECUTE format(
            'UPDATE %I.%I SET %I = %L WHERE %I IS DISTINCT FROM %L',
            target.table_schema, target.table_name, target.column_name, '#E6F0EC',
            target.column_name, '#E6F0EC'
        );
        GET DIAGNOSTICS affected = ROW_COUNT;
        RAISE NOTICE '%.%.%: % rows updated',
            target.table_schema, target.table_name, target.column_name, affected;
    END LOOP;
END;
$$;

COMMIT;
