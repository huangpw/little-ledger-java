-- ============================================================
-- 系统管理 - 参数配置 - 记账提醒菜单初始化脚本（幂等，PostgreSQL）
-- 一级目录：系统管理（已存在则复用）
-- 二级目录：参数配置（已存在则复用）
-- 三级菜单：记账提醒
-- ============================================================
BEGIN;

DO $$
DECLARE
    v_sys_dir_id    BIGINT;
    v_param_dir_id  BIGINT;
    v_reminder_id   BIGINT;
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

    -- 2. 二级目录：参数配置（存在则复用）
    SELECT id INTO v_param_dir_id
    FROM base_sys_menu
    WHERE parent_id = v_sys_dir_id AND name = '参数配置' AND type = 0
    LIMIT 1;

    IF v_param_dir_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_sys_dir_id, '参数配置', NULL, 0, 'icon-params',
            3, NULL, NULL, TRUE, TRUE
        ) RETURNING id INTO v_param_dir_id;
    END IF;

    -- 3. 三级菜单：记账提醒
    SELECT id INTO v_reminder_id
    FROM base_sys_menu
    WHERE parent_id = v_param_dir_id AND router = '/ledger/reminder' AND type = 1
    LIMIT 1;

    IF v_reminder_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_param_dir_id, '记账提醒', NULL, 1, 'icon-notice',
            10, '/ledger/reminder', 'modules/ledger/views/reminder/reminder.vue', TRUE, TRUE
        ) RETURNING id INTO v_reminder_id;
    END IF;

    -- 4. 记账提醒按钮权限
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_reminder_id AND name = '新增' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_reminder_id, '新增', 'ledger:reminder:add', 2, NULL, 1, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_reminder_id AND name = '修改' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_reminder_id, '修改', 'ledger:reminder:update,ledger:reminder:info', 2, NULL, 2, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_reminder_id AND name = '删除' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_reminder_id, '删除', 'ledger:reminder:delete', 2, NULL, 3, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_reminder_id AND name = '查询' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_reminder_id, '查询', 'ledger:reminder:page,ledger:reminder:list,ledger:reminder:info', 2, NULL, 4, NULL, NULL, TRUE, TRUE);
    END IF;
END $$;

COMMIT;
