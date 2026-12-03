-- ============================================================
-- 心愿管理 - 心愿金库菜单初始化脚本（幂等，PostgreSQL）
-- 一级目录：心愿管理（已存在则复用）
-- 二级菜单：心愿金库
-- ============================================================
BEGIN;

DO $$
DECLARE
    v_dir_id    BIGINT;
    v_vault_id  BIGINT;
BEGIN
    -- 1. 一级目录：心愿管理（存在则复用）
    SELECT id INTO v_dir_id
    FROM base_sys_menu
    WHERE parent_id IS NULL AND name = '心愿管理' AND type = 0
    LIMIT 1;

    IF v_dir_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), NULL, '心愿管理', NULL, 0, 'icon-favor',
            4, '/ledger-wish', NULL, TRUE, TRUE
        ) RETURNING id INTO v_dir_id;
    END IF;

    -- 2. 二级菜单：心愿金库
    SELECT id INTO v_vault_id
    FROM base_sys_menu
    WHERE parent_id = v_dir_id AND router = '/ledger/wish-vault' AND type = 1
    LIMIT 1;

    IF v_vault_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_dir_id, '心愿金库', NULL, 1, 'icon-amount',
            2, '/ledger/wish-vault', 'modules/ledger/views/wish-vault/wish_vault.vue', TRUE, TRUE
        ) RETURNING id INTO v_vault_id;
    END IF;

    -- 3. 心愿金库按钮权限
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_vault_id AND name = '新增' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_vault_id, '新增', 'ledger:wish-vault:add', 2, NULL, 1, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_vault_id AND name = '修改' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_vault_id, '修改', 'ledger:wish-vault:update,ledger:wish-vault:info', 2, NULL, 2, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_vault_id AND name = '删除' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_vault_id, '删除', 'ledger:wish-vault:delete', 2, NULL, 3, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_vault_id AND name = '查询' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_vault_id, '查询', 'ledger:wish-vault:page,ledger:wish-vault:list,ledger:wish-vault:info,ledger:wish-vault:summary', 2, NULL, 4, NULL, NULL, TRUE, TRUE);
    END IF;
END $$;

COMMIT;
