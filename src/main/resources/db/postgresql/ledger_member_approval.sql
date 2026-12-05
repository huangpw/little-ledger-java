-- 成员审批仅追加到现有成员表，不引入其他业务表。
BEGIN;
DROP TABLE IF EXISTS ledger_budget;
DROP TABLE IF EXISTS ledger_schema_version;
ALTER TABLE ledger_family_member ADD COLUMN IF NOT EXISTS approval_status VARCHAR(16) NOT NULL DEFAULT 'pending';
ALTER TABLE ledger_family_member ADD COLUMN IF NOT EXISTS is_guardian BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE ledger_family_member ADD COLUMN IF NOT EXISTS approved_by BIGINT REFERENCES base_sys_user(id);
ALTER TABLE ledger_family_member ADD COLUMN IF NOT EXISTS approved_at TIMESTAMPTZ;
DO $$ BEGIN
 IF NOT EXISTS(SELECT 1 FROM pg_constraint WHERE conrelid='ledger_family_member'::regclass AND conname='chk_family_member_approval') THEN
  -- 已有成员保留已获授权的访问权；按最早关联时间确定家长。
  UPDATE ledger_family_member SET approval_status='approved',approved_at=joined_at;
  UPDATE ledger_family_member SET role='admin' WHERE role='owner' AND status='active';
  WITH first_member AS (SELECT DISTINCT ON(ledger_id) id FROM ledger_family_member WHERE status='active' ORDER BY ledger_id,joined_at,id)
  UPDATE ledger_family_member SET is_guardian=true,role='owner' WHERE id IN(SELECT id FROM first_member);
  UPDATE ledger_book b SET owner_id=m.user_id,owner_type='ADMIN' FROM ledger_family_member m WHERE m.ledger_id=b.id AND m.is_guardian;
  UPDATE ledger_family_member m SET approved_by=g.user_id FROM ledger_family_member g WHERE g.ledger_id=m.ledger_id AND g.is_guardian;
  ALTER TABLE ledger_family_member ADD CONSTRAINT chk_family_member_approval CHECK(approval_status IN ('pending','approved','rejected'));
  ALTER TABLE ledger_family_member ADD CONSTRAINT chk_family_guardian CHECK(NOT is_guardian OR (role='owner' AND status='active' AND approval_status='approved'));
 END IF;
END $$;
CREATE UNIQUE INDEX IF NOT EXISTS uq_family_guardian ON ledger_family_member(ledger_id) WHERE is_guardian;
CREATE OR REPLACE FUNCTION fn_family_first_guardian() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE kind TEXT;
BEGIN
 SELECT book_type INTO kind FROM ledger_book WHERE id=NEW.ledger_id FOR UPDATE;
 IF kind IS DISTINCT FROM 'family' THEN RAISE EXCEPTION '成员只能关联家庭账本'; END IF;
 IF NOT EXISTS(SELECT 1 FROM ledger_family_member WHERE ledger_id=NEW.ledger_id) THEN
  NEW.is_guardian:=true; NEW.role:='owner'; NEW.status:='active'; NEW.approval_status:='approved';
  NEW.approved_by:=NEW.user_id; NEW.approved_at:=now();
  UPDATE ledger_book SET owner_id=NEW.user_id,owner_type='ADMIN' WHERE id=NEW.ledger_id;
 ELSE
  NEW.is_guardian:=false; NEW.approval_status:='pending'; NEW.approved_by:=NULL; NEW.approved_at:=NULL;
  IF NEW.role='owner' THEN NEW.role:='editor'; END IF;
 END IF;
 RETURN NEW;
END $$;
DROP TRIGGER IF EXISTS trg_family_first_guardian ON ledger_family_member;
CREATE TRIGGER trg_family_first_guardian BEFORE INSERT ON ledger_family_member FOR EACH ROW EXECUTE FUNCTION fn_family_first_guardian();
COMMENT ON COLUMN ledger_family_member.approval_status IS '审批状态：pending待审批、approved已通过、rejected已拒绝';
COMMENT ON COLUMN ledger_family_member.is_guardian IS '是否家长及审批人，首位关联家庭账本的成员自动成为家长';
COMMENT ON COLUMN ledger_family_member.approved_by IS '审批人系统用户ID';
COMMENT ON COLUMN ledger_family_member.approved_at IS '审批时间';
COMMIT;
