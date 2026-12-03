-- ============================================================
-- 记账管理 - 支出记账 & 收入记账菜单初始化脚本（幂等，PostgreSQL）
-- 目录：记账管理（已存在则直接复用）
-- 二级菜单：支出记账、收入记账
-- ============================================================
BEGIN;

DO $$
DECLARE
    v_dir_id     BIGINT;
    v_expense_id BIGINT;
    v_income_id  BIGINT;
BEGIN
    -- 1. 一级目录：记账管理（存在则复用）
    SELECT id INTO v_dir_id
    FROM base_sys_menu
    WHERE parent_id IS NULL AND name = '记账管理' AND type = 0
    LIMIT 1;

    IF v_dir_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), NULL, '记账管理', NULL, 0, 'icon-task',
            2, '/ledger-book', NULL, TRUE, TRUE
        ) RETURNING id INTO v_dir_id;
    END IF;

    -- 2. 二级菜单：支出记账
    SELECT id INTO v_expense_id
    FROM base_sys_menu
    WHERE parent_id = v_dir_id AND router = '/ledger/record/expense' AND type = 1
    LIMIT 1;

    IF v_expense_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_dir_id, '支出记账', NULL, 1, 'icon-goods',
            2, '/ledger/record/expense', 'modules/ledger/views/record/expense.vue', TRUE, TRUE
        ) RETURNING id INTO v_expense_id;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_expense_id AND name = '新增' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_expense_id, '新增', 'ledger:record:add', 2, NULL, 1, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_expense_id AND name = '修改' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_expense_id, '修改', 'ledger:record:update,ledger:record:info', 2, NULL, 2, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_expense_id AND name = '删除' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_expense_id, '删除', 'ledger:record:delete', 2, NULL, 3, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_expense_id AND name = '查询' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_expense_id, '查询', 'ledger:record:page,ledger:record:list,ledger:record:info,ledger:record:summary', 2, NULL, 4, NULL, NULL, TRUE, TRUE);
    END IF;

    -- 3. 二级菜单：收入记账
    SELECT id INTO v_income_id
    FROM base_sys_menu
    WHERE parent_id = v_dir_id AND router = '/ledger/record/income' AND type = 1
    LIMIT 1;

    IF v_income_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_dir_id, '收入记账', NULL, 1, 'icon-data',
            3, '/ledger/record/income', 'modules/ledger/views/record/income.vue', TRUE, TRUE
        ) RETURNING id INTO v_income_id;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_income_id AND name = '新增' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_income_id, '新增', 'ledger:record:add', 2, NULL, 1, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_income_id AND name = '修改' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_income_id, '修改', 'ledger:record:update,ledger:record:info', 2, NULL, 2, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_income_id AND name = '删除' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_income_id, '删除', 'ledger:record:delete', 2, NULL, 3, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_income_id AND name = '查询' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_income_id, '查询', 'ledger:record:page,ledger:record:list,ledger:record:info,ledger:record:summary', 2, NULL, 4, NULL, NULL, TRUE, TRUE);
    END IF;
END $$;

COMMIT;
