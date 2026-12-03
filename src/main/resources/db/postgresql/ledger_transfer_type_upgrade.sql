-- ============================================================
-- 账户转账表升级脚本：新增 transfer_type 转账类型并支持单向外部转账（幂等，PostgreSQL）
-- ============================================================
BEGIN;

ALTER TABLE ledger_transfer
    ADD COLUMN IF NOT EXISTS transfer_type VARCHAR(32) NOT NULL DEFAULT 'self_transfer';

COMMENT ON COLUMN ledger_transfer.transfer_type IS '转账类型：self_transfer=内部互转，credit_repay=信用卡还款，transfer_in=他人转入，transfer_out=转出给他人，borrow_in=借入资金，lend_out=借出资金';

ALTER TABLE ledger_transfer
    ALTER COLUMN from_account_id DROP NOT NULL,
    ALTER COLUMN to_account_id DROP NOT NULL;

ALTER TABLE ledger_transfer DROP CONSTRAINT IF EXISTS chk_transfer_diff;
ALTER TABLE ledger_transfer DROP CONSTRAINT IF EXISTS chk_transfer_type;
ALTER TABLE ledger_transfer DROP CONSTRAINT IF EXISTS chk_transfer_accounts;

ALTER TABLE ledger_transfer
    ADD CONSTRAINT chk_transfer_type
        CHECK (transfer_type IN ('self_transfer', 'credit_repay', 'transfer_in', 'transfer_out', 'borrow_in', 'lend_out')),
    ADD CONSTRAINT chk_transfer_diff
        CHECK (from_account_id IS NULL OR to_account_id IS NULL OR from_account_id <> to_account_id),
    ADD CONSTRAINT chk_transfer_accounts
        CHECK (
            (transfer_type IN ('self_transfer', 'credit_repay') AND from_account_id IS NOT NULL AND to_account_id IS NOT NULL)
            OR (transfer_type IN ('transfer_in', 'borrow_in') AND to_account_id IS NOT NULL)
            OR (transfer_type IN ('transfer_out', 'lend_out') AND from_account_id IS NOT NULL)
        );

CREATE INDEX IF NOT EXISTS idx_transfer_user_type_date
    ON ledger_transfer (user_id, transfer_type, transfer_date DESC)
    WHERE is_deleted = FALSE;

COMMIT;
