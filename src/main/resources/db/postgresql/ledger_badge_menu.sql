-- ============================================================
-- 徽章管理（一级目录）- 成就徽章 & 我的徽章（二级页面）菜单初始化脚本（幂等，PostgreSQL）
-- 结构：
--   一级目录：徽章管理
--   ├── 二级页面：成就徽章（/ledger/badge）
--   └── 二级页面：我的徽章（/ledger/badge-user）
-- ============================================================
BEGIN;

DO $$
DECLARE
    v_dir_id        BIGINT;
    v_badge_id      BIGINT;
    v_badge_user_id BIGINT;
BEGIN
    -- 1. 一级目录：徽章管理（存在则复用）
    SELECT id INTO v_dir_id
    FROM base_sys_menu
    WHERE parent_id IS NULL AND name = '徽章管理' AND type = 0
    ORDER BY id
    LIMIT 1;

    IF v_dir_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), NULL, '徽章管理', NULL, 0, 'icon-favor',
            4, NULL, NULL, TRUE, TRUE
        ) RETURNING id INTO v_dir_id;
    END IF;

    -- 2. 二级页面：成就徽章
    SELECT id INTO v_badge_id
    FROM base_sys_menu
    WHERE router = '/ledger/badge' AND type = 1
    ORDER BY id
    LIMIT 1;

    IF v_badge_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_dir_id, '成就徽章', NULL, 1, 'icon-favor',
            1, '/ledger/badge', 'modules/ledger/views/badge/badge.vue', TRUE, TRUE
        ) RETURNING id INTO v_badge_id;
    ELSE
        UPDATE base_sys_menu
        SET parent_id = v_dir_id,
            name = '成就徽章',
            order_num = 1,
            view_path = 'modules/ledger/views/badge/badge.vue',
            update_time = NOW()
        WHERE id = v_badge_id;
    END IF;

    -- 成就徽章按钮权限
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_badge_id AND name = '新增' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_badge_id, '新增', 'ledger:badge:add', 2, NULL, 1, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_badge_id AND name = '修改' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_badge_id, '修改', 'ledger:badge:update,ledger:badge:info', 2, NULL, 2, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_badge_id AND name = '删除' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_badge_id, '删除', 'ledger:badge:delete', 2, NULL, 3, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_badge_id AND name = '查询' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_badge_id, '查询', 'ledger:badge:page,ledger:badge:list,ledger:badge:info,ledger:badge:summary', 2, NULL, 4, NULL, NULL, TRUE, TRUE);
    END IF;

    -- 3. 二级页面：我的徽章
    SELECT id INTO v_badge_user_id
    FROM base_sys_menu
    WHERE router = '/ledger/badge-user' AND type = 1
    ORDER BY id
    LIMIT 1;

    IF v_badge_user_id IS NULL THEN
        INSERT INTO base_sys_menu (
            create_time, update_time, parent_id, name, perms, type, icon,
            order_num, router, view_path, keep_alive, is_show
        ) VALUES (
            NOW(), NOW(), v_dir_id, '我的徽章', NULL, 1, 'icon-star',
            2, '/ledger/badge-user', 'modules/ledger/views/badge-user/badge_user.vue', TRUE, TRUE
        ) RETURNING id INTO v_badge_user_id;
    ELSE
        UPDATE base_sys_menu
        SET parent_id = v_dir_id,
            name = '我的徽章',
            order_num = 2,
            view_path = 'modules/ledger/views/badge-user/badge_user.vue',
            update_time = NOW()
        WHERE id = v_badge_user_id;
    END IF;

    -- 我的徽章按钮权限
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_badge_user_id AND name = '新增' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_badge_user_id, '新增', 'ledger:badge-user:add', 2, NULL, 1, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_badge_user_id AND name = '修改' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_badge_user_id, '修改', 'ledger:badge-user:update,ledger:badge-user:info,ledger:badge-user:wear', 2, NULL, 2, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_badge_user_id AND name = '删除' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_badge_user_id, '删除', 'ledger:badge-user:delete', 2, NULL, 3, NULL, NULL, TRUE, TRUE);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM base_sys_menu WHERE parent_id = v_badge_user_id AND name = '查询' AND type = 2) THEN
        INSERT INTO base_sys_menu (create_time, update_time, parent_id, name, perms, type, icon, order_num, router, view_path, keep_alive, is_show)
        VALUES (NOW(), NOW(), v_badge_user_id, '查询', 'ledger:badge-user:page,ledger:badge-user:list,ledger:badge-user:info,ledger:badge-user:evaluate', 2, NULL, 4, NULL, NULL, TRUE, TRUE);
    END IF;

    -- 4. 自动将新的一级目录、两个二级页面及按钮权限授予已拥有「记账管理」或「心愿管理」权限的角色（幂等）
    INSERT INTO base_sys_role_menu (create_time, update_time, role_id, menu_id)
    SELECT NOW(), NOW(), rm.role_id, m.id
    FROM (
        SELECT DISTINCT r.role_id
        FROM base_sys_role_menu r
        JOIN base_sys_menu pm ON pm.id = r.menu_id
        WHERE pm.parent_id IS NULL AND pm.name IN ('记账管理', '心愿管理', '系统管理')
    ) rm
    CROSS JOIN (
        SELECT id FROM base_sys_menu
        WHERE id IN (v_dir_id, v_badge_id, v_badge_user_id)
           OR parent_id IN (v_badge_id, v_badge_user_id)
    ) m
    WHERE NOT EXISTS (
        SELECT 1 FROM base_sys_role_menu x
        WHERE x.role_id = rm.role_id AND x.menu_id = m.id
    );
END $$;

COMMIT;
