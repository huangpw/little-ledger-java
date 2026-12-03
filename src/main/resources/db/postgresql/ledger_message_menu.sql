-- ============================================================
-- 系统管理 - 基础设置 - 消息中心菜单初始化脚本（幂等，PostgreSQL）
-- 一级目录：系统管理（已存在则复用）
-- 二级目录：基础设置（已存在则复用）
-- 三级菜单：消息中心
-- ============================================================
BEGIN;

DO $$
DECLARE
    v_sys_dir_id    BIGINT;
    v_base_dir_id   BIGINT;
    v_message_id    BIGINT;
BEGIN
    -- 1. 一级目录：系统管理（存在则复用）
    SELECT id INTO v_sys_dir_id
    FROM base_sys_menu
    WHERE parent_id IS NULL AND name = '系统管理' AND type = 0
    LIMIT 1;

    IF v_sys_dir_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), NULL, '系统管理', NULL, 0, 'icon-set',
            11, '/sys', NULL, TRUE, TRUE
        ) RETURNING id INTO v_sys_dir_id;
    END IF;

    -- 2. 二级目录：基础设置（存在则复用）
    SELECT id INTO v_base_dir_id
    FROM base_sys_menu
    WHERE parent_id = v_sys_dir_id AND name = '基础设置' AND type = 0
    LIMIT 1;

    IF v_base_dir_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_sys_dir_id, '基础设置', NULL, 0, 'icon-params',
            3, NULL, NULL, TRUE, TRUE
        ) RETURNING id INTO v_base_dir_id;
    END IF;

    -- 3. 三级菜单：消息中心
    SELECT id INTO v_message_id
    FROM base_sys_menu
    WHERE parent_id = v_base_dir_id AND router = '/ledger/message' AND type = 1
    LIMIT 1;

    IF v_message_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_base_dir_id, '消息中心', NULL, 1, 'icon-msg',
            20, '/ledger/message', 'modules/ledger/views/message/message.vue', TRUE, TRUE
        ) RETURNING id INTO v_message_id;
    END IF;

    -- 4. 消息中心按钮权限
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_message_id AND name = '新增' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_message_id, '新增', 'ledger:message:add', 2, NULL, 1, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_message_id AND name = '修改' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_message_id, '修改', 'ledger:message:update,ledger:message:info', 2, NULL, 2, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_message_id AND name = '删除' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_message_id, '删除', 'ledger:message:delete', 2, NULL, 3, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_message_id AND name = '查询' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_message_id, '查询', 'ledger:message:page,ledger:message:list,ledger:message:info', 2, NULL, 4, NULL, NULL, TRUE, TRUE);
    END IF;
END $$;

COMMIT;
