-- ============================================================
-- 数据管理 - 图标管理菜单初始化脚本（幂等，PostgreSQL）
-- 目录：数据管理（已存在则直接复用）
-- 二级菜单：图标管理
-- ============================================================
BEGIN;

DO $$
DECLARE
    v_dir_id  BIGINT;
    v_icon_id BIGINT;
BEGIN
    -- 1. 一级目录：数据管理（存在则复用）
    SELECT id INTO v_dir_id
    FROM base_sys_menu
    WHERE parent_id IS NULL AND name = '数据管理' AND type = 0
    LIMIT 1;

    IF v_dir_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), NULL, '数据管理', NULL, 0, 'icon-data',
            7, NULL, NULL, TRUE, TRUE
        ) RETURNING id INTO v_dir_id;
    END IF;

    -- 2. 二级菜单：图标管理
    SELECT id INTO v_icon_id
    FROM base_sys_menu
    WHERE parent_id = v_dir_id AND router = '/ledger/icon' AND type = 1
    LIMIT 1;

    IF v_icon_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_dir_id, '图标管理', NULL, 1, 'icon-favor',
            4, '/ledger/icon', 'modules/ledger/views/icon/icon.vue', TRUE, TRUE
        ) RETURNING id INTO v_icon_id;
    END IF;

    -- 3. 图标管理按钮权限
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_icon_id AND name = '新增' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_icon_id, '新增', 'ledger:icon:add', 2, NULL, 1, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_icon_id AND name = '修改' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_icon_id, '修改', 'ledger:icon:update,ledger:icon:info', 2, NULL, 2, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_icon_id AND name = '删除' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_icon_id, '删除', 'ledger:icon:delete', 2, NULL, 3, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_icon_id AND name = '查询' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_icon_id, '查询', 'ledger:icon:page,ledger:icon:list,ledger:icon:info,ledger:icon:groups', 2, NULL, 4, NULL, NULL, TRUE, TRUE);
    END IF;
END $$;

COMMIT;
