-- ============================================================
-- 记账管理 - 收支分类菜单初始化脚本（幂等，PostgreSQL）
-- 目录：记账管理（已存在则直接复用）
-- 二级菜单：收支分类
-- ============================================================
BEGIN;

DO $$
DECLARE
    v_dir_id      BIGINT;
    v_category_id BIGINT;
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

    -- 2. 二级菜单：收支分类
    SELECT id INTO v_category_id
    FROM base_sys_menu
    WHERE parent_id = v_dir_id AND router = '/ledger/category' AND type = 1
    LIMIT 1;

    IF v_category_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_dir_id, '收支分类', NULL, 1, 'icon-dict',
            1, '/ledger/category', 'modules/ledger/views/category/category.vue', TRUE, TRUE
        ) RETURNING id INTO v_category_id;
    END IF;

    -- 3. 收支分类按钮权限
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_category_id AND name = '新增' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_category_id, '新增', 'ledger:category:add', 2, NULL, 1, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_category_id AND name = '修改' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_category_id, '修改', 'ledger:category:update,ledger:category:info', 2, NULL, 2, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_category_id AND name = '删除' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_category_id, '删除', 'ledger:category:delete', 2, NULL, 3, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_category_id AND name = '查询' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_category_id, '查询', 'ledger:category:page,ledger:category:list,ledger:category:info,ledger:category:tree', 2, NULL, 4, NULL, NULL, TRUE, TRUE);
    END IF;
END $$;

COMMIT;
