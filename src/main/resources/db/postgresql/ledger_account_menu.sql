-- ============================================================
-- 账户管理菜单初始化脚本（幂等，PostgreSQL）
-- 目录：账户管理
-- 二级菜单：账户类型管理、账户管理
-- ============================================================
BEGIN;

DO $$
DECLARE
    v_dir_id          BIGINT;
    v_account_type_id BIGINT;
    v_account_id      BIGINT;
BEGIN
    -- 1. 一级目录：账户管理
    SELECT id INTO v_dir_id
    FROM base_sys_menu
    WHERE parent_id IS NULL AND name = '账户管理' AND type = 0
    LIMIT 1;

    IF v_dir_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), NULL, '账户管理', NULL, 0, 'icon-data',
            1, '/ledger', NULL, TRUE, TRUE
        ) RETURNING id INTO v_dir_id;
    END IF;

    -- 2. 二级菜单：账户类型管理
    SELECT id INTO v_account_type_id
    FROM base_sys_menu
    WHERE parent_id = v_dir_id AND router = '/ledger/account-type' AND type = 1
    LIMIT 1;

    IF v_account_type_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_dir_id, '账户类型管理', NULL, 1, 'icon-dict',
            1, '/ledger/account-type', 'modules/ledger/views/account/account_type.vue', TRUE, TRUE
        ) RETURNING id INTO v_account_type_id;
    END IF;

    -- 账户类型管理按钮权限
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_account_type_id AND name = '新增' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_account_type_id, '新增', 'ledger:accountType:add', 2, NULL, 1, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_account_type_id AND name = '修改' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_account_type_id, '修改', 'ledger:accountType:update,ledger:accountType:info', 2, NULL, 2, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_account_type_id AND name = '删除' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_account_type_id, '删除', 'ledger:accountType:delete', 2, NULL, 3, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_account_type_id AND name = '查询' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_account_type_id, '查询', 'ledger:accountType:page,ledger:accountType:list,ledger:accountType:info,ledger:accountType:tree', 2, NULL, 4, NULL, NULL, TRUE, TRUE);
    END IF;

    -- 3. 二级菜单：账户管理
    SELECT id INTO v_account_id
    FROM base_sys_menu
    WHERE parent_id = v_dir_id AND router = '/ledger/account' AND type = 1
    LIMIT 1;

    IF v_account_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_dir_id, '账户管理', NULL, 1, 'icon-goods',
            2, '/ledger/account', 'modules/ledger/views/account/account.vue', TRUE, TRUE
        ) RETURNING id INTO v_account_id;
    END IF;

    -- 账户管理按钮权限
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_account_id AND name = '新增' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_account_id, '新增', 'ledger:account:add', 2, NULL, 1, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_account_id AND name = '修改' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_account_id, '修改', 'ledger:account:update,ledger:account:info', 2, NULL, 2, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_account_id AND name = '删除' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_account_id, '删除', 'ledger:account:delete', 2, NULL, 3, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_account_id AND name = '查询' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_account_id, '查询', 'ledger:account:page,ledger:account:list,ledger:account:info,ledger:account:tree,ledger:account:typeTree', 2, NULL, 4, NULL, NULL, TRUE, TRUE);
    END IF;
END $$;

COMMIT;
