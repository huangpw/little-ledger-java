-- 恢复家庭成员关系：ledger_book.id + base_sys_user.id，保留内部身份用于历史业务关联。
BEGIN;
SELECT pg_advisory_xact_lock(hashtext('ledger_family_member_restore'));
DO $$ BEGIN
 IF to_regclass('ledger_family_member') IS NULL THEN
  IF EXISTS(SELECT 1 FROM ledger_book_member m JOIN ledger_book b ON b.id=m.ledger_id JOIN ledger_book_identity i ON i.id=m.user_id LEFT JOIN base_sys_user u ON i.source_type='ADMIN' AND u.id=i.source_user_id WHERE b.book_type='family' AND u.id IS NULL) THEN
   RAISE EXCEPTION '存在无法关联base_sys_user的家庭成员，请先修复账号映射';
  END IF;
  ALTER TABLE ledger_book_member RENAME TO ledger_family_member;
  ALTER TABLE ledger_family_member RENAME COLUMN user_id TO identity_id;
  ALTER TABLE ledger_family_member ADD COLUMN user_id BIGINT;
  ALTER TABLE ledger_family_member DISABLE TRIGGER trg_family_member_owner;
  UPDATE ledger_family_member m SET user_id=u.id FROM ledger_book_identity i JOIN base_sys_user u ON u.id=i.source_user_id WHERE m.identity_id=i.id AND i.source_type='ADMIN';
  ALTER TABLE ledger_family_member ADD CONSTRAINT fk_family_member_sys_user FOREIGN KEY(user_id) REFERENCES base_sys_user(id);
  ALTER TABLE ledger_family_member RENAME CONSTRAINT ledger_book_member_user_id_fkey TO fk_family_member_identity;
 END IF;
END $$;
CREATE UNIQUE INDEX IF NOT EXISTS uq_family_member_book_user ON ledger_family_member(ledger_id,user_id) WHERE user_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_family_member_sys_user ON ledger_family_member(user_id,status,ledger_id);
CREATE OR REPLACE FUNCTION fn_family_member_user() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE source_id BIGINT; source_domain TEXT; kind TEXT;
BEGIN
 IF NEW.identity_id IS NULL AND NEW.user_id IS NOT NULL THEN
  INSERT INTO ledger_book_identity(source_type,source_user_id,display_name)
  SELECT 'ADMIN',u.id,coalesce(nullif(u.nick_name,''),nullif(u.name,''),u.username) FROM base_sys_user u WHERE u.id=NEW.user_id
  ON CONFLICT(source_type,source_user_id) DO UPDATE SET display_name=excluded.display_name
  RETURNING id INTO NEW.identity_id;
 END IF;
 SELECT source_user_id,source_type INTO source_id,source_domain FROM ledger_book_identity WHERE id=NEW.identity_id;
 SELECT book_type INTO kind FROM ledger_book WHERE id=NEW.ledger_id;
 IF source_domain='ADMIN' AND EXISTS(SELECT 1 FROM base_sys_user WHERE id=source_id) THEN
  IF NEW.user_id IS NOT NULL AND NEW.user_id<>source_id THEN RAISE EXCEPTION '成员系统用户与业务身份不一致'; END IF;
  NEW.user_id:=source_id;
 ELSIF NEW.user_id IS NOT NULL OR kind='family' THEN
  RAISE EXCEPTION '家庭成员必须关联有效的base_sys_user账号';
 END IF;
 RETURN NEW;
END $$;
DROP TRIGGER IF EXISTS trg_family_member_user ON ledger_family_member;
CREATE TRIGGER trg_family_member_user BEFORE INSERT OR UPDATE ON ledger_family_member FOR EACH ROW EXECUTE FUNCTION fn_family_member_user();
CREATE OR REPLACE FUNCTION fn_family_owner_consistency() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE book_id BIGINT; expected BIGINT; actual BIGINT; owners BIGINT;
BEGIN
 IF TG_TABLE_NAME='ledger_book' THEN book_id:=COALESCE(NEW.id,OLD.id); ELSE book_id:=COALESCE(NEW.ledger_id,OLD.ledger_id); END IF;
 SELECT owner_id INTO expected FROM ledger_book WHERE id=book_id;
 IF expected IS NULL THEN RETURN NULL; END IF;
 SELECT count(*),min(identity_id) INTO owners,actual FROM ledger_family_member WHERE ledger_id=book_id AND role='owner' AND status='active';
 IF owners<>1 OR actual<>expected THEN RAISE EXCEPTION '账本必须有且只有一个有效创建者'; END IF;
 RETURN NULL;
END $$;
ALTER TABLE ledger_family_member ENABLE TRIGGER trg_family_member_owner;
COMMENT ON TABLE ledger_family_member IS '账本与系统用户的成员关系；家庭成员必须关联base_sys_user，个人账本保留所有者记录';
COMMENT ON COLUMN ledger_family_member.id IS '成员关系主键ID';
COMMENT ON COLUMN ledger_family_member.ledger_id IS '关联账本ID，引用ledger_book.id';
COMMENT ON COLUMN ledger_family_member.user_id IS '关联系统用户ID，引用base_sys_user.id；仅历史无账号个人账本或APP个人账本可为空';
COMMENT ON COLUMN ledger_family_member.identity_id IS '内部业务身份ID，引用ledger_book_identity.id，用于历史付款人与审计关联';
COMMENT ON COLUMN ledger_family_member.role IS '成员角色：owner创建者、admin管理员、editor记账成员、viewer只读成员';
COMMENT ON COLUMN ledger_family_member.status IS '成员状态：active有效、left已退出、removed已移除';
COMMENT ON COLUMN ledger_family_member.joined_at IS '加入账本时间';
COMMENT ON COLUMN ledger_family_member.left_at IS '退出或移除时间';
COMMENT ON COLUMN ledger_family_member.notify_enabled IS '是否接收账本站内通知';
INSERT INTO ledger_schema_version(version) VALUES('family-member-sys-user-v1') ON CONFLICT DO NOTHING;
COMMIT;
