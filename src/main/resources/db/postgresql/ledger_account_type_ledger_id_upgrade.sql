-- ============================================================
-- 账户类型表追加 ledger_id 及索引升级脚本（幂等，PostgreSQL）
-- 规则：每个人有一份个人账本数据（ledger_id = 个人账本ID），
--       每个家庭账本仅有一份公共数据（ledger_id = 家庭账本ID），
--       系统预设模板固定为 user_id = 0, ledger_id = 0, is_system = TRUE。
-- ============================================================
BEGIN;

-- 1. 确保 ledger_book 存在 is_system 字段
ALTER TABLE public.ledger_book
    ADD COLUMN IF NOT EXISTS is_system BOOLEAN NOT NULL DEFAULT FALSE;
COMMENT ON COLUMN public.ledger_book.is_system IS '是否为系统预设账本（true=系统预设，false=用户自建）';

-- 2. 为 ledger_account_type 追加 ledger_id 字段
ALTER TABLE public.ledger_account_type
    ADD COLUMN IF NOT EXISTS ledger_id BIGINT NOT NULL DEFAULT 0;
COMMENT ON COLUMN public.ledger_account_type.ledger_id IS '所属账本ID（0表示系统预设模板，>0对应 ledger_book.id）';

-- 3. 升级唯一索引：从 (user_id, type_code) 升级为 (user_id, ledger_id, type_code)
DROP INDEX IF EXISTS public.uk_account_type_code;
DROP INDEX IF EXISTS public.uk_account_type_user_code;

CREATE UNIQUE INDEX IF NOT EXISTS uk_account_type_user_ledger_code
    ON public.ledger_account_type (user_id, ledger_id, type_code)
    WHERE is_deleted = FALSE;

-- 4. 账本维度查询索引
CREATE INDEX IF NOT EXISTS idx_account_type_ledger_parent_sort
    ON public.ledger_account_type (ledger_id, parent_id, sort_order)
    WHERE is_deleted = FALSE;

COMMIT;
