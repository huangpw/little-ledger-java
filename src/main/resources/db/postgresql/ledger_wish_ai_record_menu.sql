-- ============================================================
-- 心愿管理 - AI识物添加菜单初始化脚本（幂等，PostgreSQL）
-- 一级目录：心愿管理（已存在则复用）
-- 二级菜单：AI识物添加
-- ============================================================
BEGIN;

DO $$
DECLARE
    v_dir_id  BIGINT;
    v_ai_id   BIGINT;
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

    -- 2. 二级菜单：AI识物添加
    SELECT id INTO v_ai_id
    FROM base_sys_menu
    WHERE parent_id = v_dir_id AND router = '/ledger/wish-ai-record' AND type = 1
    LIMIT 1;

    IF v_ai_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_dir_id, 'AI识物添加', NULL, 1, 'icon-camera',
            3, '/ledger/wish-ai-record', 'modules/ledger/views/wish-vault/wish_ai_record.vue', TRUE, TRUE
        ) RETURNING id INTO v_ai_id;
    END IF;

    -- 3. AI识物添加按钮权限
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_ai_id AND name = '新增' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_ai_id, '新增', 'ledger:wish-ai-record:add', 2, NULL, 1, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_ai_id AND name = '修改' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_ai_id, '修改', 'ledger:wish-ai-record:update,ledger:wish-ai-record:info', 2, NULL, 2, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_ai_id AND name = '删除' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_ai_id, '删除', 'ledger:wish-ai-record:delete', 2, NULL, 3, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_ai_id AND name = '查询' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_ai_id, '查询', 'ledger:wish-ai-record:page,ledger:wish-ai-record:list,ledger:wish-ai-record:info,ledger:wish-ai-record:summary', 2, NULL, 4, NULL, NULL, TRUE, TRUE);
    END IF;
END $$;

COMMIT;
