-- 统一个人/家庭账本存储。先部署新版后端；本脚本一个事务内迁移并删除旧表。
BEGIN;
SET LOCAL lock_timeout='15s';
SELECT pg_advisory_xact_lock(hashtext('ledger_book_unify'));
CREATE TABLE IF NOT EXISTS ledger_schema_version(version VARCHAR(100) PRIMARY KEY, applied_at TIMESTAMPTZ NOT NULL DEFAULT now());
DO $$ DECLARE constraint_row RECORD; BEGIN
 IF NOT EXISTS(SELECT 1 FROM ledger_schema_version WHERE version='unified-books-v1') THEN
 ALTER TABLE ledger_family_identity RENAME TO ledger_book_identity;
 ALTER TABLE ledger_family_member RENAME TO ledger_book_member;
 ALTER TABLE ledger_family_invite RENAME TO ledger_book_invite;
 ALTER TABLE ledger_family_entry RENAME TO ledger_account_entry;
 ALTER TABLE ledger_family_budget RENAME TO ledger_budget;
 ALTER TABLE ledger_family_audit RENAME TO ledger_book_audit;
 ALTER TABLE ledger_family_request RENAME TO ledger_book_request;
 ALTER TABLE ledger_family_file RENAME TO ledger_book_file;
 ALTER TABLE ledger_family_notification RENAME TO ledger_book_notification;
 ALTER TABLE ledger_family_ownership RENAME TO ledger_book_ownership;

 EXECUTE replace(pg_get_functiondef('fn_family_owner_consistency()'::regprocedure),'ledger_family_member','ledger_book_member');
 ALTER TABLE ledger_book ADD COLUMN book_type VARCHAR(16) NOT NULL DEFAULT 'family' CHECK(book_type IN ('personal','family'));
 -- 用户ID保留原账号ID，user_type区分后台和APP账号，避免同号越权。
 ALTER TABLE ledger_account ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 0;
 ALTER TABLE ledger_account ADD COLUMN IF NOT EXISTS ledger_id BIGINT DEFAULT 0;
 ALTER TABLE ledger_account ADD COLUMN IF NOT EXISTS user_type VARCHAR(16) NOT NULL DEFAULT 'ADMIN';
 ALTER TABLE ledger_account_type ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 0;
 ALTER TABLE ledger_account_type ADD COLUMN IF NOT EXISTS ledger_id BIGINT DEFAULT 0;
 ALTER TABLE ledger_account_type ADD COLUMN IF NOT EXISTS user_type VARCHAR(16) NOT NULL DEFAULT 'ADMIN';
 ALTER TABLE ledger_category ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 0;
 ALTER TABLE ledger_category ADD COLUMN IF NOT EXISTS ledger_id BIGINT DEFAULT 0;
 ALTER TABLE ledger_category ADD COLUMN IF NOT EXISTS user_type VARCHAR(16) NOT NULL DEFAULT 'ADMIN';
 ALTER TABLE ledger_record ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 0;
 ALTER TABLE ledger_record ADD COLUMN IF NOT EXISTS ledger_id BIGINT DEFAULT 0;
 ALTER TABLE ledger_record ADD COLUMN IF NOT EXISTS user_type VARCHAR(16) NOT NULL DEFAULT 'ADMIN';
 ALTER TABLE ledger_record_ai_log ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 0;
 ALTER TABLE ledger_record_ai_log ADD COLUMN IF NOT EXISTS ledger_id BIGINT DEFAULT 0;
 ALTER TABLE ledger_record_ai_log ADD COLUMN IF NOT EXISTS user_type VARCHAR(16) NOT NULL DEFAULT 'ADMIN';
 ALTER TABLE ledger_transfer ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 0;
 ALTER TABLE ledger_transfer ADD COLUMN IF NOT EXISTS ledger_id BIGINT DEFAULT 0;
 ALTER TABLE ledger_transfer ADD COLUMN IF NOT EXISTS user_type VARCHAR(16) NOT NULL DEFAULT 'ADMIN';
 ALTER TABLE ledger_wish ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 0;
 ALTER TABLE ledger_wish ADD COLUMN IF NOT EXISTS ledger_id BIGINT DEFAULT 0;
 ALTER TABLE ledger_wish ADD COLUMN IF NOT EXISTS user_type VARCHAR(16) NOT NULL DEFAULT 'ADMIN';
 ALTER TABLE ledger_wish_ai_record ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 0;
 ALTER TABLE ledger_wish_ai_record ADD COLUMN IF NOT EXISTS ledger_id BIGINT DEFAULT 0;
 ALTER TABLE ledger_wish_ai_record ADD COLUMN IF NOT EXISTS user_type VARCHAR(16) NOT NULL DEFAULT 'ADMIN';
 ALTER TABLE ledger_wish_link ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 0;
 ALTER TABLE ledger_wish_link ADD COLUMN IF NOT EXISTS ledger_id BIGINT DEFAULT 0;
 ALTER TABLE ledger_wish_link ADD COLUMN IF NOT EXISTS user_type VARCHAR(16) NOT NULL DEFAULT 'ADMIN';
 ALTER TABLE ledger_wish_vault ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 0;
 ALTER TABLE ledger_wish_vault ADD COLUMN IF NOT EXISTS ledger_id BIGINT DEFAULT 0;
 ALTER TABLE ledger_wish_vault ADD COLUMN IF NOT EXISTS user_type VARCHAR(16) NOT NULL DEFAULT 'ADMIN';
 ALTER TABLE ledger_reminder ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 0;
 ALTER TABLE ledger_reminder ADD COLUMN IF NOT EXISTS ledger_id BIGINT DEFAULT 0;
 ALTER TABLE ledger_reminder ADD COLUMN IF NOT EXISTS user_type VARCHAR(16) NOT NULL DEFAULT 'ADMIN';

 ALTER TABLE ledger_account ADD COLUMN kind VARCHAR(16) NOT NULL DEFAULT 'normal' CHECK(kind IN ('normal','advance','wish'));
 ALTER TABLE ledger_account ADD COLUMN responsible_id BIGINT REFERENCES ledger_book_identity(id);
 ALTER TABLE ledger_account ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
 ALTER TABLE ledger_account ADD COLUMN archived BOOLEAN NOT NULL DEFAULT false;
 ALTER TABLE ledger_category ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
 ALTER TABLE ledger_category ADD COLUMN archived BOOLEAN NOT NULL DEFAULT false;
 ALTER TABLE ledger_record ADD COLUMN payer_id BIGINT REFERENCES ledger_book_identity(id);
 ALTER TABLE ledger_record ADD COLUMN created_identity_id BIGINT REFERENCES ledger_book_identity(id);
 ALTER TABLE ledger_record ADD COLUMN updated_identity_id BIGINT REFERENCES ledger_book_identity(id);
 ALTER TABLE ledger_record ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
 ALTER TABLE ledger_transfer ADD COLUMN created_identity_id BIGINT REFERENCES ledger_book_identity(id);
 ALTER TABLE ledger_transfer ADD COLUMN is_reversed BOOLEAN NOT NULL DEFAULT false;
 ALTER TABLE ledger_transfer ADD COLUMN reversed_by BIGINT REFERENCES ledger_book_identity(id);
 ALTER TABLE ledger_transfer ADD COLUMN reversed_at TIMESTAMPTZ;
 ALTER TABLE ledger_wish ADD COLUMN account_id BIGINT REFERENCES ledger_account(id);
 ALTER TABLE ledger_wish ADD COLUMN created_identity_id BIGINT REFERENCES ledger_book_identity(id);
 ALTER TABLE ledger_wish ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
 ALTER TABLE ledger_wish ADD COLUMN archived BOOLEAN NOT NULL DEFAULT false;
 ALTER TABLE ledger_record_ai_log ADD COLUMN file_id BIGINT;
 ALTER TABLE ledger_record_ai_log ADD COLUMN result JSONB;
 ALTER TABLE ledger_record_ai_log ADD COLUMN creator_id BIGINT REFERENCES ledger_book_identity(id);
 -- 为现有个人数据建立真实账本；历史0/1等占位账本统一迁入该用户的个人账本。
 CREATE TEMP TABLE personal_owners(user_id BIGINT PRIMARY KEY) ON COMMIT DROP;
 INSERT INTO personal_owners SELECT DISTINCT user_id FROM ledger_account WHERE user_id>0 ON CONFLICT DO NOTHING;
 INSERT INTO personal_owners SELECT DISTINCT user_id FROM ledger_account_type WHERE user_id>0 ON CONFLICT DO NOTHING;
 INSERT INTO personal_owners SELECT DISTINCT user_id FROM ledger_category WHERE user_id>0 ON CONFLICT DO NOTHING;
 INSERT INTO personal_owners SELECT DISTINCT user_id FROM ledger_record WHERE user_id>0 ON CONFLICT DO NOTHING;
 INSERT INTO personal_owners SELECT DISTINCT user_id FROM ledger_record_ai_log WHERE user_id>0 ON CONFLICT DO NOTHING;
 INSERT INTO personal_owners SELECT DISTINCT user_id FROM ledger_transfer WHERE user_id>0 ON CONFLICT DO NOTHING;
 INSERT INTO personal_owners SELECT DISTINCT user_id FROM ledger_wish WHERE user_id>0 ON CONFLICT DO NOTHING;
 INSERT INTO personal_owners SELECT DISTINCT user_id FROM ledger_wish_ai_record WHERE user_id>0 ON CONFLICT DO NOTHING;
 INSERT INTO personal_owners SELECT DISTINCT user_id FROM ledger_wish_link WHERE user_id>0 ON CONFLICT DO NOTHING;
 INSERT INTO personal_owners SELECT DISTINCT user_id FROM ledger_wish_vault WHERE user_id>0 ON CONFLICT DO NOTHING;
 INSERT INTO personal_owners SELECT DISTINCT user_id FROM ledger_reminder WHERE user_id>0 ON CONFLICT DO NOTHING;
 INSERT INTO personal_owners SELECT id FROM base_sys_user ON CONFLICT DO NOTHING;
 INSERT INTO ledger_book_identity(source_type,source_user_id,display_name)
 SELECT 'ADMIN',p.user_id,coalesce(nullif(u.nick_name,''),nullif(u.name,''),u.username,'用户#'||p.user_id)
 FROM personal_owners p LEFT JOIN base_sys_user u ON u.id=p.user_id ON CONFLICT DO NOTHING;
 INSERT INTO ledger_book(name,owner_id,book_type) SELECT '个人账本',i.id,'personal' FROM ledger_book_identity i
 WHERE i.source_type='ADMIN' AND NOT EXISTS(SELECT 1 FROM ledger_book b WHERE b.owner_id=i.id AND b.book_type='personal');
 INSERT INTO ledger_book_member(ledger_id,user_id,role)
 SELECT b.id,b.owner_id,'owner' FROM ledger_book b WHERE b.book_type='personal' ON CONFLICT DO NOTHING;
 UPDATE ledger_account t SET ledger_id=b.id FROM ledger_book_identity i JOIN ledger_book b ON b.owner_id=i.id AND b.book_type='personal' WHERE i.source_type=t.user_type AND i.source_user_id=t.user_id AND t.user_id>0;
 UPDATE ledger_account_type t SET ledger_id=b.id FROM ledger_book_identity i JOIN ledger_book b ON b.owner_id=i.id AND b.book_type='personal' WHERE i.source_type=t.user_type AND i.source_user_id=t.user_id AND t.user_id>0;
 UPDATE ledger_category t SET ledger_id=b.id FROM ledger_book_identity i JOIN ledger_book b ON b.owner_id=i.id AND b.book_type='personal' WHERE i.source_type=t.user_type AND i.source_user_id=t.user_id AND t.user_id>0;
 UPDATE ledger_record t SET ledger_id=b.id FROM ledger_book_identity i JOIN ledger_book b ON b.owner_id=i.id AND b.book_type='personal' WHERE i.source_type=t.user_type AND i.source_user_id=t.user_id AND t.user_id>0;
 UPDATE ledger_record_ai_log t SET ledger_id=b.id FROM ledger_book_identity i JOIN ledger_book b ON b.owner_id=i.id AND b.book_type='personal' WHERE i.source_type=t.user_type AND i.source_user_id=t.user_id AND t.user_id>0;
 UPDATE ledger_transfer t SET ledger_id=b.id FROM ledger_book_identity i JOIN ledger_book b ON b.owner_id=i.id AND b.book_type='personal' WHERE i.source_type=t.user_type AND i.source_user_id=t.user_id AND t.user_id>0;
 UPDATE ledger_wish t SET ledger_id=b.id FROM ledger_book_identity i JOIN ledger_book b ON b.owner_id=i.id AND b.book_type='personal' WHERE i.source_type=t.user_type AND i.source_user_id=t.user_id AND t.user_id>0;
 UPDATE ledger_wish_ai_record t SET ledger_id=b.id FROM ledger_book_identity i JOIN ledger_book b ON b.owner_id=i.id AND b.book_type='personal' WHERE i.source_type=t.user_type AND i.source_user_id=t.user_id AND t.user_id>0;
 UPDATE ledger_wish_link t SET ledger_id=b.id FROM ledger_book_identity i JOIN ledger_book b ON b.owner_id=i.id AND b.book_type='personal' WHERE i.source_type=t.user_type AND i.source_user_id=t.user_id AND t.user_id>0;
 UPDATE ledger_wish_vault t SET ledger_id=b.id FROM ledger_book_identity i JOIN ledger_book b ON b.owner_id=i.id AND b.book_type='personal' WHERE i.source_type=t.user_type AND i.source_user_id=t.user_id AND t.user_id>0;
 UPDATE ledger_reminder t SET ledger_id=b.id FROM ledger_book_identity i JOIN ledger_book b ON b.owner_id=i.id AND b.book_type='personal' WHERE i.source_type=t.user_type AND i.source_user_id=t.user_id AND t.user_id>0;

 UPDATE ledger_record r SET payer_id=i.id,created_identity_id=i.id,updated_identity_id=i.id FROM ledger_book_identity i WHERE i.source_type=r.user_type AND i.source_user_id=r.user_id;
 UPDATE ledger_transfer r SET created_identity_id=i.id FROM ledger_book_identity i WHERE i.source_type=r.user_type AND i.source_user_id=r.user_id;
 UPDATE ledger_record_ai_log r SET creator_id=i.id FROM ledger_book_identity i WHERE i.source_type=r.user_type AND i.source_user_id=r.user_id;

 INSERT INTO ledger_category(ledger_id,user_id,user_type,category_name,category_code,direction,include_in_total,icon,icon_color,icon_bg_color,is_system)
 SELECT b.id,i.source_user_id,i.source_type,c.category_name,c.category_code,c.direction,c.include_in_total,c.icon,'#006C3E','#E6F0EC',false
 FROM ledger_book b JOIN ledger_book_identity i ON i.id=b.owner_id CROSS JOIN ledger_category c
 WHERE b.book_type='personal' AND c.ledger_id=0 AND c.user_id=0 AND c.is_system AND NOT c.is_deleted AND c.is_selectable AND c.status=1
 AND NOT EXISTS(SELECT 1 FROM ledger_category owned WHERE owned.ledger_id=b.id AND owned.category_code=c.category_code AND NOT owned.is_deleted);
 -- ID映射：新记录使用目标表序列，解决个人表和家庭表主键碰撞。
 CREATE TEMP TABLE family_id_map(kind TEXT,old_id BIGINT,new_id BIGINT,PRIMARY KEY(kind,old_id)) ON COMMIT DROP;
 PERFORM setval(pg_get_serial_sequence('ledger_account','id'),greatest(coalesce((SELECT max(id) FROM ledger_account),0),1),true);
 INSERT INTO family_id_map SELECT 'account',id,nextval(pg_get_serial_sequence('ledger_account','id')) FROM ledger_family_account;
 PERFORM setval(pg_get_serial_sequence('ledger_category','id'),greatest(coalesce((SELECT max(id) FROM ledger_category),0),1),true);
 INSERT INTO family_id_map SELECT 'category',id,nextval(pg_get_serial_sequence('ledger_category','id')) FROM ledger_family_category;
 PERFORM setval(pg_get_serial_sequence('ledger_record','id'),greatest(coalesce((SELECT max(id) FROM ledger_record),0),1),true);
 INSERT INTO family_id_map SELECT 'record',id,nextval(pg_get_serial_sequence('ledger_record','id')) FROM ledger_family_record;
 PERFORM setval(pg_get_serial_sequence('ledger_transfer','id'),greatest(coalesce((SELECT max(id) FROM ledger_transfer),0),1),true);
 INSERT INTO family_id_map SELECT 'transfer',id,nextval(pg_get_serial_sequence('ledger_transfer','id')) FROM ledger_family_transfer;
 PERFORM setval(pg_get_serial_sequence('ledger_wish','id'),greatest(coalesce((SELECT max(id) FROM ledger_wish),0),1),true);
 INSERT INTO family_id_map SELECT 'wish',id,nextval(pg_get_serial_sequence('ledger_wish','id')) FROM ledger_family_wish;
 PERFORM setval(pg_get_serial_sequence('ledger_record_ai_log','id'),greatest(coalesce((SELECT max(id) FROM ledger_record_ai_log),0),1),true);
 INSERT INTO family_id_map SELECT 'ai_draft',id,nextval(pg_get_serial_sequence('ledger_record_ai_log','id')) FROM ledger_family_ai_draft;

 INSERT INTO ledger_account(id,user_id,user_type,ledger_id,account_name,kind,responsible_id,current_balance,initial_balance,archived,status,version,created_at)
 SELECT x.new_id,i.source_user_id,i.source_type,f.ledger_id,f.name,f.kind,f.responsible_id,f.balance,f.opening_balance,f.archived,CASE WHEN f.archived THEN 0 ELSE 1 END,f.version,f.created_at
 FROM ledger_family_account f JOIN family_id_map x ON x.kind='account' AND x.old_id=f.id JOIN ledger_book b ON b.id=f.ledger_id JOIN ledger_book_identity i ON i.id=b.owner_id;
 INSERT INTO ledger_category(id,user_id,user_type,ledger_id,category_name,category_code,direction,include_in_total,icon,icon_color,icon_bg_color,archived,status,version,is_system)
 SELECT x.new_id,i.source_user_id,i.source_type,f.ledger_id,f.name,f.code,f.direction,f.include_in_total,f.icon,f.icon_color,f.icon_bg_color,f.archived,CASE WHEN f.archived THEN 0 ELSE 1 END,f.version,false
 FROM ledger_family_category f JOIN family_id_map x ON x.kind='category' AND x.old_id=f.id JOIN ledger_book b ON b.id=f.ledger_id JOIN ledger_book_identity i ON i.id=b.owner_id;
 INSERT INTO ledger_record(id,user_id,user_type,ledger_id,account_id,category_id,direction,amount,payer_id,created_by,updated_by,created_identity_id,updated_identity_id,record_time,record_date,include_in_total,remark,source_type,is_deleted,version,created_at,updated_at)
 SELECT x.new_id,i.source_user_id,i.source_type,f.ledger_id,ac.new_id,ca.new_id,f.direction,f.amount,f.payer_id,i.source_user_id,ui.source_user_id,f.created_by,f.updated_by,f.record_time,f.record_date,f.include_in_total,f.remark,f.source_type,f.is_deleted,f.version,f.created_at,f.updated_at
 FROM ledger_family_record f JOIN family_id_map x ON x.kind='record' AND x.old_id=f.id JOIN family_id_map ac ON ac.kind='account' AND ac.old_id=f.account_id JOIN family_id_map ca ON ca.kind='category' AND ca.old_id=f.category_id JOIN ledger_book_identity i ON i.id=f.created_by JOIN ledger_book_identity ui ON ui.id=f.updated_by;
 INSERT INTO ledger_transfer(id,user_id,user_type,ledger_id,from_account_id,to_account_id,amount,remark,created_by,created_identity_id,created_at,is_reversed,reversed_by,reversed_at)
 SELECT x.new_id,i.source_user_id,i.source_type,f.ledger_id,ac.new_id,tc.new_id,f.amount,f.remark,i.source_user_id,f.created_by,f.created_at,f.is_reversed,f.reversed_by,f.reversed_at
 FROM ledger_family_transfer f JOIN family_id_map x ON x.kind='transfer' AND x.old_id=f.id JOIN family_id_map ac ON ac.kind='account' AND ac.old_id=f.from_account_id JOIN family_id_map tc ON tc.kind='account' AND tc.old_id=f.to_account_id JOIN ledger_book_identity i ON i.id=f.created_by;
 INSERT INTO ledger_wish(id,user_id,user_type,ledger_id,account_id,wish_name,target_amount,target_date,created_by,created_identity_id,archived,status,version,created_at)
 SELECT x.new_id,i.source_user_id,i.source_type,f.ledger_id,ac.new_id,f.name,f.target_amount,f.target_date,i.source_user_id,f.created_by,f.archived,CASE WHEN f.archived THEN 6 ELSE 1 END,f.version,f.created_at
 FROM ledger_family_wish f JOIN family_id_map x ON x.kind='wish' AND x.old_id=f.id JOIN family_id_map ac ON ac.kind='account' AND ac.old_id=f.account_id JOIN ledger_book_identity i ON i.id=f.created_by;
 INSERT INTO ledger_record_ai_log(id,user_id,user_type,ledger_id,file_id,result,creator_id,image_url,record_id,is_adopted,created_at)
 SELECT x.new_id,i.source_user_id,i.source_type,f.ledger_id,f.file_id,f.result,f.creator_id,'',r.new_id,f.record_id IS NOT NULL,f.created_at
 FROM ledger_family_ai_draft f JOIN family_id_map x ON x.kind='ai_draft' AND x.old_id=f.id LEFT JOIN family_id_map r ON r.kind='record' AND r.old_id=f.record_id JOIN ledger_book_identity i ON i.id=f.creator_id;
 -- 将协作表外键改指向统一业务表。
 FOR constraint_row IN SELECT conrelid::regclass AS tbl,conname FROM pg_constraint WHERE contype='f' AND confrelid IN
 ('ledger_family_account'::regclass,'ledger_family_category'::regclass,'ledger_family_record'::regclass,'ledger_family_transfer'::regclass,'ledger_family_wish'::regclass) LOOP
 EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I',constraint_row.tbl,constraint_row.conname); END LOOP;
 UPDATE ledger_account_entry e SET account_id=x.new_id FROM family_id_map x WHERE x.kind='account' AND e.account_id=x.old_id;
 UPDATE ledger_account_entry e SET source_id=x.new_id FROM family_id_map x WHERE x.kind=CASE WHEN e.source_type LIKE 'record%' THEN 'record' WHEN e.source_type LIKE 'transfer%' THEN 'transfer' WHEN e.source_type='opening' THEN 'account' END AND e.source_id=x.old_id;
 UPDATE ledger_budget e SET category_id=x.new_id FROM family_id_map x WHERE x.kind='category' AND e.category_id=x.old_id;
 UPDATE ledger_book_file e SET record_id=x.new_id FROM family_id_map x WHERE x.kind='record' AND e.record_id=x.old_id;
 UPDATE ledger_book_audit a SET entity_id=x.new_id FROM family_id_map x WHERE a.entity_id=x.old_id AND x.kind=CASE
 WHEN a.action IN ('新增账单','修改账单','删除账单') THEN 'record'
 WHEN a.action IN ('新增账户','修改账户') THEN 'account'
 WHEN a.action IN ('内部转账','垫付报销','撤销转账') THEN 'transfer'
 WHEN a.action='维护分类' THEN 'category'
 WHEN a.action='维护共同心愿' THEN 'wish' END;
 -- 旧幂等结果含旧ID，保留请求键并标注迁移完成，避免重放产生重复账。
 UPDATE ledger_book_request SET response=jsonb_build_object('migrated',true,'notice','账本数据已迁移，请刷新查看最新记录');
 INSERT INTO ledger_account_entry(ledger_id,account_id,amount,balance_after,source_type,source_id,actor_id)
 SELECT a.ledger_id,a.id,a.current_balance,a.current_balance,'migration',a.id,i.id FROM ledger_account a JOIN ledger_book_identity i ON i.source_type=a.user_type AND i.source_user_id=a.user_id WHERE a.current_balance<>0 AND NOT EXISTS(SELECT 1 FROM ledger_account_entry e WHERE e.account_id=a.id);
 ALTER TABLE ledger_account_entry ADD CONSTRAINT fk_entry_account FOREIGN KEY(account_id) REFERENCES ledger_account(id);
 ALTER TABLE ledger_budget ADD CONSTRAINT fk_budget_category FOREIGN KEY(category_id) REFERENCES ledger_category(id);
 ALTER TABLE ledger_book_file ADD CONSTRAINT fk_book_file_record FOREIGN KEY(record_id) REFERENCES ledger_record(id);
 ALTER TABLE ledger_record_ai_log ADD CONSTRAINT fk_ai_book_file FOREIGN KEY(file_id) REFERENCES ledger_book_file(id);
 -- 确认每张家庭业务表完整迁入，再删除旧表，不使用CASCADE。
 IF (SELECT count(*) FROM ledger_family_account)<>(SELECT count(*) FROM family_id_map x JOIN ledger_account t ON t.id=x.new_id WHERE x.kind='account') THEN RAISE EXCEPTION 'account迁移数量不一致'; END IF;
 IF (SELECT count(*) FROM ledger_family_category)<>(SELECT count(*) FROM family_id_map x JOIN ledger_category t ON t.id=x.new_id WHERE x.kind='category') THEN RAISE EXCEPTION 'category迁移数量不一致'; END IF;
 IF (SELECT count(*) FROM ledger_family_record)<>(SELECT count(*) FROM family_id_map x JOIN ledger_record t ON t.id=x.new_id WHERE x.kind='record') THEN RAISE EXCEPTION 'record迁移数量不一致'; END IF;
 IF (SELECT count(*) FROM ledger_family_transfer)<>(SELECT count(*) FROM family_id_map x JOIN ledger_transfer t ON t.id=x.new_id WHERE x.kind='transfer') THEN RAISE EXCEPTION 'transfer迁移数量不一致'; END IF;
 IF (SELECT count(*) FROM ledger_family_wish)<>(SELECT count(*) FROM family_id_map x JOIN ledger_wish t ON t.id=x.new_id WHERE x.kind='wish') THEN RAISE EXCEPTION 'wish迁移数量不一致'; END IF;
 IF (SELECT count(*) FROM ledger_family_ai_draft)<>(SELECT count(*) FROM family_id_map x JOIN ledger_record_ai_log t ON t.id=x.new_id WHERE x.kind='ai_draft') THEN RAISE EXCEPTION 'ai_draft迁移数量不一致'; END IF;
 DROP TABLE ledger_family_ai_draft;
 DROP TABLE ledger_family_record;
 DROP TABLE ledger_family_transfer;
 DROP TABLE ledger_family_wish;
 DROP TABLE ledger_family_account;
 DROP TABLE ledger_family_category;
 INSERT INTO ledger_schema_version(version) VALUES('unified-books-v1');
 END IF;
END $$;
-- 清理早期升级版本为已具备完整分录的账户重复生成的期初行；只删除去掉后恰好平账的迁移行。
DELETE FROM ledger_account_entry m USING ledger_account a
WHERE m.account_id=a.id AND m.source_type='migration'
 AND EXISTS(SELECT 1 FROM ledger_account_entry e WHERE e.account_id=a.id AND e.id<>m.id)
 AND (SELECT sum(e.amount) FROM ledger_account_entry e WHERE e.account_id=a.id AND e.id<>m.id)=a.current_balance;
CREATE INDEX IF NOT EXISTS idx_ledger_account_book_scope ON ledger_account(ledger_id,user_id,user_type);
CREATE INDEX IF NOT EXISTS idx_ledger_account_type_book_scope ON ledger_account_type(ledger_id,user_id,user_type);
CREATE INDEX IF NOT EXISTS idx_ledger_category_book_scope ON ledger_category(ledger_id,user_id,user_type);
CREATE INDEX IF NOT EXISTS idx_ledger_record_book_scope ON ledger_record(ledger_id,user_id,user_type);
CREATE INDEX IF NOT EXISTS idx_ledger_record_ai_log_book_scope ON ledger_record_ai_log(ledger_id,user_id,user_type);
CREATE INDEX IF NOT EXISTS idx_ledger_transfer_book_scope ON ledger_transfer(ledger_id,user_id,user_type);
CREATE INDEX IF NOT EXISTS idx_ledger_wish_book_scope ON ledger_wish(ledger_id,user_id,user_type);
CREATE INDEX IF NOT EXISTS idx_ledger_wish_ai_record_book_scope ON ledger_wish_ai_record(ledger_id,user_id,user_type);
CREATE INDEX IF NOT EXISTS idx_ledger_wish_link_book_scope ON ledger_wish_link(ledger_id,user_id,user_type);
CREATE INDEX IF NOT EXISTS idx_ledger_wish_vault_book_scope ON ledger_wish_vault(ledger_id,user_id,user_type);
CREATE INDEX IF NOT EXISTS idx_ledger_reminder_book_scope ON ledger_reminder(ledger_id,user_id,user_type);
SET CONSTRAINTS ALL IMMEDIATE;
DROP INDEX IF EXISTS uk_account_type_code;
DROP INDEX IF EXISTS uk_account_type_user_code;
CREATE UNIQUE INDEX uk_account_type_code ON ledger_account_type(ledger_id,user_type,user_id,type_code) WHERE NOT is_deleted AND type_code<>'';
DROP INDEX IF EXISTS uk_category_code;
CREATE UNIQUE INDEX uk_category_code ON ledger_category(ledger_id,user_type,user_id,category_code) WHERE NOT is_deleted AND category_code<>'';
CREATE UNIQUE INDEX IF NOT EXISTS uq_book_personal_owner ON ledger_book(owner_id) WHERE book_type='personal';
CREATE UNIQUE INDEX IF NOT EXISTS uq_account_advance_member ON ledger_account(ledger_id,responsible_id) WHERE kind='advance' AND NOT is_deleted;
ALTER TABLE ledger_account DROP CONSTRAINT IF EXISTS chk_book_advance_balance;
ALTER TABLE ledger_account ADD CONSTRAINT chk_book_advance_balance CHECK(kind<>'advance' OR (responsible_id IS NOT NULL AND current_balance<=0));
ALTER TABLE ledger_account DROP CONSTRAINT IF EXISTS chk_book_wish_balance;
ALTER TABLE ledger_account ADD CONSTRAINT chk_book_wish_balance CHECK(kind<>'wish' OR current_balance>=0);
DROP INDEX IF EXISTS uk_account_user_default;
CREATE UNIQUE INDEX IF NOT EXISTS uk_account_book_default ON ledger_account(ledger_id,user_id,user_type) WHERE is_default AND NOT is_deleted;
-- 系统分类/账户类型仍为 user_id=0, ledger_id=0；用户业务必须属于有效账本。
CREATE OR REPLACE FUNCTION fn_family_owner_consistency() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE book_id BIGINT; expected BIGINT; actual BIGINT; owners BIGINT;
BEGIN
 IF TG_TABLE_NAME='ledger_book' THEN book_id:=COALESCE(NEW.id,OLD.id); ELSE book_id:=COALESCE(NEW.ledger_id,OLD.ledger_id); END IF;
 SELECT owner_id INTO expected FROM ledger_book WHERE id=book_id;
 IF expected IS NULL THEN RETURN NULL; END IF;
 SELECT count(*),min(user_id) INTO owners,actual FROM ledger_book_member WHERE ledger_id=book_id AND role='owner' AND status='active';
 IF owners<>1 OR actual<>expected THEN RAISE EXCEPTION '账本必须有且只有一个有效创建者'; END IF;
 RETURN NULL;
END $$;
COMMENT ON COLUMN ledger_book.book_type IS '账本类型：personal个人，family家庭；由服务端解析，不信任客户端类型';
COMMENT ON TABLE ledger_book_member IS '账本成员权限，个人账本仅所有者；家庭账本按角色授权';
-- 统一业务外键防止跨账本引用；历史系统分类使用0仍按原外键校验。
DO $$ BEGIN
 IF NOT EXISTS(SELECT 1 FROM pg_constraint WHERE conname='fk_unified_account_book') THEN
  ALTER TABLE ledger_account ADD CONSTRAINT fk_unified_account_book FOREIGN KEY(ledger_id) REFERENCES ledger_book(id) NOT VALID;
  ALTER TABLE ledger_record ADD CONSTRAINT fk_unified_record_book FOREIGN KEY(ledger_id) REFERENCES ledger_book(id) NOT VALID;
  ALTER TABLE ledger_transfer ADD CONSTRAINT fk_unified_transfer_book FOREIGN KEY(ledger_id) REFERENCES ledger_book(id) NOT VALID;
  ALTER TABLE ledger_wish ADD CONSTRAINT fk_unified_wish_book FOREIGN KEY(ledger_id) REFERENCES ledger_book(id) NOT VALID;
  ALTER TABLE ledger_record_ai_log ADD CONSTRAINT fk_unified_ai_book FOREIGN KEY(ledger_id) REFERENCES ledger_book(id) NOT VALID;
 END IF;
END $$;
ALTER TABLE ledger_account VALIDATE CONSTRAINT fk_unified_account_book;
ALTER TABLE ledger_record VALIDATE CONSTRAINT fk_unified_record_book;
ALTER TABLE ledger_transfer VALIDATE CONSTRAINT fk_unified_transfer_book;
ALTER TABLE ledger_wish VALIDATE CONSTRAINT fk_unified_wish_book;
ALTER TABLE ledger_record_ai_log VALIDATE CONSTRAINT fk_unified_ai_book;
-- 数据库再校验一次同账本关联，防止其他写入路径绕过服务层。
CREATE OR REPLACE FUNCTION fn_ledger_validate_scope() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE kind TEXT; owner_source BIGINT; owner_type TEXT; ref_book BIGINT; source_identity BIGINT;
BEGIN
 IF NEW.ledger_id IS NULL OR NEW.ledger_id<=0 THEN
  IF TG_TABLE_NAME IN ('ledger_category','ledger_account_type') AND NEW.user_id=0 THEN RETURN NEW; END IF;
  RAISE EXCEPTION '业务数据必须指定有效账本ID';
 END IF;
 SELECT b.book_type,i.source_user_id,i.source_type INTO kind,owner_source,owner_type FROM ledger_book b JOIN ledger_book_identity i ON i.id=b.owner_id WHERE b.id=NEW.ledger_id;
 IF kind IS NULL THEN RAISE EXCEPTION '账本不存在'; END IF;
 IF kind='personal' AND (NEW.user_id IS DISTINCT FROM owner_source OR NEW.user_type IS DISTINCT FROM owner_type) THEN RAISE EXCEPTION '个人账本用户归属不匹配'; END IF;
 SELECT id INTO source_identity FROM ledger_book_identity WHERE source_user_id=NEW.user_id AND source_type=NEW.user_type;
 IF TG_TABLE_NAME='ledger_record' THEN
  NEW.created_identity_id:=coalesce(NEW.created_identity_id,source_identity);
  NEW.updated_identity_id:=coalesce(NEW.updated_identity_id,source_identity);
  NEW.payer_id:=coalesce(NEW.payer_id,source_identity);
  SELECT ledger_id INTO ref_book FROM ledger_account WHERE id=NEW.account_id;
  IF ref_book IS DISTINCT FROM NEW.ledger_id THEN RAISE EXCEPTION '流水账户与账本不匹配'; END IF;
  SELECT ledger_id INTO ref_book FROM ledger_category WHERE id=NEW.category_id;
  IF ref_book IS DISTINCT FROM NEW.ledger_id AND ref_book<>0 THEN RAISE EXCEPTION '流水分类与账本不匹配'; END IF;
 ELSIF TG_TABLE_NAME='ledger_transfer' THEN
  NEW.created_identity_id:=coalesce(NEW.created_identity_id,source_identity);
  IF NEW.from_account_id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM ledger_account WHERE id=NEW.from_account_id AND ledger_id=NEW.ledger_id) THEN RAISE EXCEPTION '转出账户与账本不匹配'; END IF;
  IF NEW.to_account_id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM ledger_account WHERE id=NEW.to_account_id AND ledger_id=NEW.ledger_id) THEN RAISE EXCEPTION '转入账户与账本不匹配'; END IF;
 ELSIF TG_TABLE_NAME='ledger_wish' THEN
  NEW.created_identity_id:=coalesce(NEW.created_identity_id,source_identity);
 ELSIF TG_TABLE_NAME='ledger_record_ai_log' THEN
  NEW.creator_id:=coalesce(NEW.creator_id,source_identity);
 END IF;
 IF TG_OP='UPDATE' AND TG_TABLE_NAME IN ('ledger_account','ledger_category','ledger_record','ledger_wish') THEN
  IF NEW.version=OLD.version AND (to_jsonb(NEW)-ARRAY['updated_at','balance_after']) IS DISTINCT FROM (to_jsonb(OLD)-ARRAY['updated_at','balance_after']) THEN
   NEW.version:=OLD.version+1;
  END IF;
 END IF;
 RETURN NEW;
END $$;
DO $$ DECLARE t TEXT; BEGIN
 FOREACH t IN ARRAY ARRAY['ledger_account','ledger_account_type','ledger_category','ledger_record','ledger_transfer','ledger_wish','ledger_record_ai_log','ledger_wish_ai_record','ledger_wish_link','ledger_wish_vault','ledger_reminder'] LOOP
  EXECUTE format('DROP TRIGGER IF EXISTS trg_unified_scope ON %I',t);
  EXECUTE format('CREATE TRIGGER trg_unified_scope BEFORE INSERT OR UPDATE ON %I FOR EACH ROW EXECUTE FUNCTION fn_ledger_validate_scope()',t);
 END LOOP;
END $$;
DO $$ DECLARE r RECORD; n TEXT; BEGIN
 FOR r IN SELECT c.relname,c.relkind FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname=current_schema() AND c.relname LIKE 'ledger_family_%' LOOP
  n:=replace(r.relname,'ledger_family_','ledger_book_');
  IF r.relkind='S' THEN EXECUTE format('ALTER SEQUENCE %I RENAME TO %I',r.relname,n);
  ELSIF r.relkind='i' THEN EXECUTE format('ALTER INDEX %I RENAME TO %I',r.relname,n); END IF;
 END LOOP;
 FOR r IN SELECT conrelid::regclass tbl,conname FROM pg_constraint WHERE connamespace=current_schema()::regnamespace AND conname LIKE 'ledger_family_%' LOOP
  EXECUTE format('ALTER TABLE %s RENAME CONSTRAINT %I TO %I',r.tbl,r.conname,replace(r.conname,'ledger_family_','ledger_book_'));
 END LOOP;
END $$;
COMMIT;
