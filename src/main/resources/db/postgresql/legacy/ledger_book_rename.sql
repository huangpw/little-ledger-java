-- 原地更名账本主表：ledger_family_book -> ledger_book。PostgreSQL，可重复执行。
-- 与新版后端配套部署；不复制、不删除账本，不变更账本 ID 或家庭关联表。
BEGIN;
SET LOCAL lock_timeout = '10s';
DO $$
DECLARE schema_name TEXT := current_schema();
BEGIN
 PERFORM pg_advisory_xact_lock(hashtext('ledger_book_rename'));
 IF to_regclass(format('%I.ledger_family_book',schema_name)) IS NOT NULL
    AND to_regclass(format('%I.ledger_book',schema_name)) IS NOT NULL THEN
  RAISE EXCEPTION '新旧账本表同时存在，无法安全重命名；请先核对数据';
 END IF;
 IF to_regclass(format('%I.ledger_family_book',schema_name)) IS NOT NULL THEN
  ALTER TABLE ledger_family_book RENAME TO ledger_book;
 ELSIF to_regclass(format('%I.ledger_book',schema_name)) IS NULL THEN
  RAISE EXCEPTION '未找到账本表；新安装请执行 ledger_book.sql';
 END IF;
 IF EXISTS(SELECT 1 FROM pg_constraint WHERE conrelid='ledger_book'::regclass AND conname='ledger_family_book_pkey') THEN
  ALTER TABLE ledger_book RENAME CONSTRAINT ledger_family_book_pkey TO ledger_book_pkey;
 END IF;
 IF EXISTS(SELECT 1 FROM pg_constraint WHERE conrelid='ledger_book'::regclass AND conname='ledger_family_book_owner_id_fkey') THEN
  ALTER TABLE ledger_book RENAME CONSTRAINT ledger_family_book_owner_id_fkey TO ledger_book_owner_id_fkey;
 END IF;
 IF EXISTS(SELECT 1 FROM pg_constraint WHERE conrelid='ledger_book'::regclass AND conname='ledger_family_book_status_check') THEN
  ALTER TABLE ledger_book RENAME CONSTRAINT ledger_family_book_status_check TO ledger_book_status_check;
 END IF;
 IF to_regclass(format('%I.ledger_family_book_id_seq',schema_name)) IS NOT NULL THEN
  ALTER SEQUENCE ledger_family_book_id_seq RENAME TO ledger_book_id_seq;
 END IF;
END $$;

-- PostgreSQL 自动保持外键对表 OID 的引用；函数体中的 SQL 字符串须明确更新。
CREATE OR REPLACE FUNCTION fn_family_owner_consistency() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE book_id BIGINT; expected BIGINT; actual BIGINT; owners BIGINT;
BEGIN
 IF TG_TABLE_NAME='ledger_book' THEN
  book_id := COALESCE(NEW.id,OLD.id);
 ELSE
  book_id := COALESCE(NEW.ledger_id,OLD.ledger_id);
 END IF;
 SELECT owner_id INTO expected FROM ledger_book WHERE id=book_id;
 IF expected IS NULL THEN RETURN NULL; END IF;
 SELECT count(*),min(user_id) INTO owners,actual FROM ledger_family_member WHERE ledger_id=book_id AND role='owner' AND status='active';
 IF owners<>1 OR actual<>expected THEN RAISE EXCEPTION '家庭账本必须有且只有一个有效创建者'; END IF;
 RETURN NULL;
END $$;
-- 重建同一约束触发器，使 pg_trigger 与 pg_constraint 的名称保持一致。
DROP TRIGGER IF EXISTS trg_family_book_owner ON ledger_book;
DROP TRIGGER IF EXISTS trg_ledger_book_owner ON ledger_book;
CREATE CONSTRAINT TRIGGER trg_ledger_book_owner AFTER INSERT OR UPDATE ON ledger_book
 DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION fn_family_owner_consistency();
COMMIT;
