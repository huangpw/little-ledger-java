-- 账户类型系统置顶字段升级（幂等）。
BEGIN;
ALTER TABLE ledger_account_type ADD COLUMN IF NOT EXISTS is_pinned BOOLEAN NOT NULL DEFAULT FALSE;
COMMENT ON COLUMN ledger_account_type.is_pinned IS '是否系统置顶，同级内优先显示';
COMMIT;
