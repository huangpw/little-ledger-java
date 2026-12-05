-- 简化为账本+家庭成员+原有业务表。执行前备份；不使用DROP CASCADE。
BEGIN;
SELECT pg_advisory_xact_lock(hashtext('ledger_simple_books'));
DO $$ DECLARE r RECORD; BEGIN
 IF EXISTS(SELECT 1 FROM ledger_schema_version WHERE version='simple-books-v1') THEN RETURN; END IF;
 ALTER TABLE ledger_book ADD COLUMN owner_type VARCHAR(16) NOT NULL DEFAULT 'ADMIN';
 ALTER TABLE ledger_book DROP CONSTRAINT ledger_book_owner_id_fkey;
 DROP TRIGGER IF EXISTS trg_family_book_owner ON ledger_book;
 DROP TRIGGER IF EXISTS trg_ledger_book_owner ON ledger_book;
 DROP TRIGGER IF EXISTS trg_family_member_owner ON ledger_family_member;
 DROP TRIGGER IF EXISTS trg_family_member_user ON ledger_family_member;
 UPDATE ledger_book b SET owner_id=i.source_user_id,owner_type=i.source_type FROM ledger_book_identity i WHERE i.id=b.owner_id;
 -- 用户关系仅保留家庭成员，个人账本直接用owner_id判断。
 DELETE FROM ledger_family_member m USING ledger_book b WHERE b.id=m.ledger_id AND b.book_type='personal';
 IF EXISTS(SELECT 1 FROM ledger_family_member WHERE user_id IS NULL) THEN RAISE EXCEPTION '家庭成员存在未关联的系统用户'; END IF;
 ALTER TABLE ledger_family_member DROP COLUMN identity_id;
 ALTER TABLE ledger_family_member DROP COLUMN notify_enabled;
 ALTER TABLE ledger_family_member ALTER COLUMN user_id SET NOT NULL;
 FOR r IN SELECT event_object_table FROM information_schema.triggers WHERE trigger_schema=current_schema() AND trigger_name='trg_unified_scope' GROUP BY event_object_table LOOP
  EXECUTE format('DROP TRIGGER trg_unified_scope ON %I',r.event_object_table);
 END LOOP;
 -- 将历史共享分类、账户字段恢复成原表可用的数据。
 UPDATE ledger_account SET status=CASE WHEN archived THEN 0 ELSE status END;
 UPDATE ledger_category SET status=CASE WHEN archived THEN 0 ELSE status END;
 UPDATE ledger_wish SET saved_amount=a.current_balance FROM ledger_account a WHERE ledger_wish.account_id=a.id;
 UPDATE ledger_record_ai_log SET raw_response=coalesce(raw_response,result);
 -- 清理只为额外协作表存在的列；正式账单、余额和原附件字段全部保留。
 ALTER TABLE ledger_record_ai_log DROP COLUMN file_id, DROP COLUMN creator_id, DROP COLUMN result;
 ALTER TABLE ledger_record DROP COLUMN payer_id, DROP COLUMN created_identity_id, DROP COLUMN updated_identity_id, DROP COLUMN version;
 ALTER TABLE ledger_transfer DROP COLUMN created_identity_id, DROP COLUMN is_reversed, DROP COLUMN reversed_by, DROP COLUMN reversed_at;
 ALTER TABLE ledger_wish DROP COLUMN created_identity_id, DROP COLUMN account_id, DROP COLUMN version, DROP COLUMN archived;
 ALTER TABLE ledger_account DROP COLUMN kind, DROP COLUMN responsible_id, DROP COLUMN version, DROP COLUMN archived;
 ALTER TABLE ledger_category DROP COLUMN version, DROP COLUMN archived;
 DROP TABLE ledger_book_audit,ledger_book_notification,ledger_book_request,ledger_book_ownership,ledger_book_invite,ledger_account_entry,ledger_budget,ledger_book_file;
 DROP TABLE ledger_book_identity;
 DROP FUNCTION IF EXISTS fn_family_member_user();
 DROP FUNCTION IF EXISTS fn_family_owner_consistency();
 DROP INDEX IF EXISTS uq_book_personal_owner;
 CREATE UNIQUE INDEX uq_book_personal_owner ON ledger_book(owner_id,owner_type) WHERE book_type='personal';
 INSERT INTO ledger_schema_version(version) VALUES('simple-books-v1');
 END $$;
CREATE OR REPLACE FUNCTION fn_ledger_validate_scope() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE kind TEXT; owner_source BIGINT; owner_domain TEXT; ref_book BIGINT;
BEGIN
 IF NEW.ledger_id IS NULL OR NEW.ledger_id<=0 THEN
  IF TG_TABLE_NAME IN ('ledger_category','ledger_account_type') AND NEW.user_id=0 THEN RETURN NEW; END IF;
  RAISE EXCEPTION '业务数据必须指定有效账本ID';
 END IF;
 SELECT book_type,owner_id,owner_type INTO kind,owner_source,owner_domain FROM ledger_book WHERE id=NEW.ledger_id;
 IF kind IS NULL THEN RAISE EXCEPTION '账本不存在'; END IF;
 IF kind='personal' AND (NEW.user_id IS DISTINCT FROM owner_source OR NEW.user_type IS DISTINCT FROM owner_domain) THEN RAISE EXCEPTION '个人账本用户归属不匹配'; END IF;
 IF TG_TABLE_NAME='ledger_record' THEN
  SELECT ledger_id INTO ref_book FROM ledger_account WHERE id=NEW.account_id;
  IF ref_book IS DISTINCT FROM NEW.ledger_id THEN RAISE EXCEPTION '流水账户与账本不匹配'; END IF;
  SELECT ledger_id INTO ref_book FROM ledger_category WHERE id=NEW.category_id;
  IF ref_book IS DISTINCT FROM NEW.ledger_id AND ref_book IS DISTINCT FROM 0::BIGINT THEN RAISE EXCEPTION '流水分类与账本不匹配'; END IF;
 ELSIF TG_TABLE_NAME='ledger_transfer' THEN
  IF NEW.from_account_id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM ledger_account WHERE id=NEW.from_account_id AND ledger_id=NEW.ledger_id) THEN RAISE EXCEPTION '转出账户与账本不匹配'; END IF;
  IF NEW.to_account_id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM ledger_account WHERE id=NEW.to_account_id AND ledger_id=NEW.ledger_id) THEN RAISE EXCEPTION '转入账户与账本不匹配'; END IF;
 END IF;
 RETURN NEW;
END $$;
DO $$ DECLARE t TEXT; BEGIN
 FOREACH t IN ARRAY ARRAY['ledger_account','ledger_account_type','ledger_category','ledger_record','ledger_transfer','ledger_wish','ledger_record_ai_log','ledger_wish_ai_record','ledger_wish_link','ledger_wish_vault','ledger_reminder'] LOOP
  EXECUTE format('DROP TRIGGER IF EXISTS trg_unified_scope ON %I',t);
  EXECUTE format('CREATE TRIGGER trg_unified_scope BEFORE INSERT OR UPDATE ON %I FOR EACH ROW EXECUTE FUNCTION fn_ledger_validate_scope()',t);
 END LOOP;
END $$;
COMMENT ON TABLE ledger_family_member IS '家庭账本与系统用户的成员关系';
COMMENT ON COLUMN ledger_book.owner_id IS '创建者用户ID，由owner_type标识登录域；家庭账本关联base_sys_user.id';
COMMENT ON COLUMN ledger_book.owner_type IS '创建者登录域：ADMIN系统用户、APP移动端用户';
COMMIT;
