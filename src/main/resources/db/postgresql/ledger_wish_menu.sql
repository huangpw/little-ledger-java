-- ============================================================
-- 心愿管理菜单初始化脚本（幂等，PostgreSQL）
-- 一级目录：心愿管理（不存在则创建）
-- 二级菜单：心愿管理
-- ============================================================
BEGIN;

DO $$
DECLARE
    v_dir_id   BIGINT;
    v_wish_id  BIGINT;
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

    -- 2. 二级菜单：心愿管理
    SELECT id INTO v_wish_id
    FROM base_sys_menu
    WHERE parent_id = v_dir_id AND router = '/ledger/wish' AND type = 1
    LIMIT 1;

    IF v_wish_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_dir_id, '心愿管理', NULL, 1, 'icon-favor',
            1, '/ledger/wish', 'modules/ledger/views/wish/wish.vue', TRUE, TRUE
        ) RETURNING id INTO v_wish_id;
    END IF;

    -- 3. 心愿管理按钮权限
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_wish_id AND name = '新增' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_wish_id, '新增', 'ledger:wish:add', 2, NULL, 1, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_wish_id AND name = '修改' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_wish_id, '修改', 'ledger:wish:update,ledger:wish:info', 2, NULL, 2, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_wish_id AND name = '删除' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_wish_id, '删除', 'ledger:wish:delete', 2, NULL, 3, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_wish_id AND name = '查询' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_wish_id, '查询', 'ledger:wish:page,ledger:wish:list,ledger:wish:info,ledger:wish:summary', 2, NULL, 4, NULL, NULL, TRUE, TRUE);
    END IF;
END $$;

COMMIT;
