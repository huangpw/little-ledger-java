-- ============================================================
-- 记账管理 - 账户转账菜单初始化脚本（幂等，PostgreSQL）
-- 目录：记账管理（已存在则直接复用）
-- 二级菜单：账户转账
-- ============================================================
BEGIN;

DO $$
DECLARE
    v_dir_id      BIGINT;
    v_transfer_id BIGINT;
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

    -- 2. 二级菜单：账户转账
    SELECT id INTO v_transfer_id
    FROM base_sys_menu
    WHERE parent_id = v_dir_id AND router = '/ledger/transfer' AND type = 1
    LIMIT 1;

    IF v_transfer_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_dir_id, '账户转账', NULL, 1, 'icon-amount',
            4, '/ledger/transfer', 'modules/ledger/views/transfer/transfer.vue', TRUE, TRUE
        ) RETURNING id INTO v_transfer_id;
    END IF;

    -- 3. 账户转账按钮权限
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_transfer_id AND name = '新增' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_transfer_id, '新增', 'ledger:transfer:add', 2, NULL, 1, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_transfer_id AND name = '修改' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_transfer_id, '修改', 'ledger:transfer:update,ledger:transfer:info', 2, NULL, 2, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_transfer_id AND name = '删除' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_transfer_id, '删除', 'ledger:transfer:delete', 2, NULL, 3, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_transfer_id AND name = '查询' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_transfer_id, '查询', 'ledger:transfer:page,ledger:transfer:list,ledger:transfer:info,ledger:transfer:summary', 2, NULL, 4, NULL, NULL, TRUE, TRUE);
    END IF;
END $$;

COMMIT;
