-- 账户管理 > 账本管理。可重复执行；仅追加菜单，不改变家庭成员的业务权限。
-- 家庭表由 ledger_book.sql 建立。
BEGIN;
DO $$
DECLARE
    v_dir BIGINT;
    v_book BIGINT;
BEGIN
    -- 串行化相同迁移，避免并发执行产生重复菜单。
    PERFORM pg_advisory_xact_lock(hashtext('ledger_book_menu'));
    SELECT id INTO v_dir FROM base_sys_menu
      WHERE name='账户管理' AND type=0 AND (parent_id IS NULL OR parent_id=0)
      ORDER BY id LIMIT 1;
    IF v_dir IS NULL THEN
        INSERT INTO base_sys_menu(create_time,update_time,parent_id,name,type,icon,order_num,router,keep_alive,is_show)
          VALUES(now(),now(),NULL,'账户管理',0,'icon-data',2,'/ledger',TRUE,TRUE)
          RETURNING id INTO v_dir;
    END IF;
    SELECT id INTO v_book FROM base_sys_menu WHERE router='/ledger/book' AND type=1 ORDER BY id LIMIT 1;
    IF v_book IS NULL THEN
        INSERT INTO base_sys_menu(create_time,update_time,parent_id,name,type,icon,order_num,router,view_path,keep_alive,is_show)
          SELECT now(),now(),v_dir,'账本管理',1,'icon-menu',coalesce(max(order_num),0)+1,
            '/ledger/book','modules/ledger/views/book/index.vue',FALSE,TRUE
          FROM base_sys_menu WHERE parent_id=v_dir
          RETURNING id INTO v_book;
    ELSE
        UPDATE base_sys_menu SET parent_id=v_dir,name='账本管理',view_path='modules/ledger/views/book/index.vue',
          keep_alive=FALSE,is_show=TRUE,update_time=now() WHERE id=v_book;
    END IF;
    -- 继承已有账户目录/页面的菜单可见性；家庭数据授权始终由成员关系校验。
    INSERT INTO base_sys_role_menu(create_time,update_time,role_id,menu_id)
      SELECT now(),now(),roles.role_id,v_book FROM (
        SELECT DISTINCT rm.role_id FROM base_sys_role_menu rm JOIN base_sys_menu m ON m.id=rm.menu_id
          WHERE m.id=v_dir OR m.parent_id=v_dir
        UNION SELECT id FROM base_sys_role WHERE label='SUPER_ADMIN'
      ) roles
      WHERE NOT EXISTS(SELECT 1 FROM base_sys_role_menu rm WHERE rm.role_id=roles.role_id AND rm.menu_id=v_book);
END $$;
COMMIT;
