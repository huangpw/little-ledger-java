-- ============================================================
-- 系统管理 - 基础设置 - AI提示词菜单初始化脚本（幂等，PostgreSQL）
-- 一级目录：系统管理（已存在则复用）
-- 二级目录：基础设置（已存在则复用）
-- 三级菜单：AI提示词
-- ============================================================
BEGIN;

DO $$
DECLARE
    v_sys_dir_id    BIGINT;
    v_base_dir_id   BIGINT;
    v_prompt_id     BIGINT;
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

    -- 3. 三级菜单：AI提示词
    SELECT id INTO v_prompt_id
    FROM base_sys_menu
    WHERE parent_id = v_base_dir_id AND router = '/ledger/ai-prompt' AND type = 1
    LIMIT 1;

    IF v_prompt_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_base_dir_id, 'AI提示词', NULL, 1, 'icon-component',
            40, '/ledger/ai-prompt', 'modules/ledger/views/ai-prompt/ai_prompt.vue', TRUE, TRUE
        ) RETURNING id INTO v_prompt_id;
    END IF;

    -- 4. AI提示词按钮权限
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_prompt_id AND name = '新增' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_prompt_id, '新增', 'ledger:ai-prompt:add', 2, NULL, 1, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_prompt_id AND name = '修改' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_prompt_id, '修改', 'ledger:ai-prompt:update,ledger:ai-prompt:info', 2, NULL, 2, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_prompt_id AND name = '删除' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_prompt_id, '删除', 'ledger:ai-prompt:delete', 2, NULL, 3, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_prompt_id AND name = '查询' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_prompt_id, '查询', 'ledger:ai-prompt:page,ledger:ai-prompt:list,ledger:ai-prompt:info,ledger:ai-prompt:summary,ledger:ai-prompt:by-code', 2, NULL, 4, NULL, NULL, TRUE, TRUE);
    END IF;
END $$;

COMMIT;
