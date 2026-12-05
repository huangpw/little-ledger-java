-- ============================================================
-- 账本表(ledger_book)、账户类型表(ledger_account_type)、收支分类表(ledger_category)
-- 追加系统预设原数据关联字段 system_preset_id（幂等，PostgreSQL）
-- ============================================================
BEGIN;

-- 1. 账本管理表 ledger_book
ALTER TABLE public.ledger_book
    ADD COLUMN IF NOT EXISTS system_preset_id BIGINT;

COMMENT ON COLUMN public.ledger_book.system_preset_id
    IS '关联的系统预设账本原数据 ID（复制自系统预设时写入 ledger_book.id；系统预设自身或用户自建为 NULL）';

CREATE INDEX IF NOT EXISTS idx_ledger_book_system_preset_id
    ON public.ledger_book (system_preset_id)
    WHERE system_preset_id IS NOT NULL;

-- 2. 账户类型表 ledger_account_type
ALTER TABLE public.ledger_account_type
    ADD COLUMN IF NOT EXISTS system_preset_id BIGINT;

COMMENT ON COLUMN public.ledger_account_type.system_preset_id
    IS '关联的系统预设账户类型原数据 ID（复制自系统预设时写入 ledger_account_type.id；系统预设自身或用户自建为 NULL）';

CREATE INDEX IF NOT EXISTS idx_ledger_account_type_ledger_preset
    ON public.ledger_account_type (ledger_id, system_preset_id)
    WHERE is_deleted = FALSE AND system_preset_id IS NOT NULL;

-- 3. 收支分类树表 ledger_category
ALTER TABLE public.ledger_category
    ADD COLUMN IF NOT EXISTS system_preset_id BIGINT;

COMMENT ON COLUMN public.ledger_category.system_preset_id
    IS '关联的系统预设收支分类原数据 ID（复制自系统预设时写入 ledger_category.id；系统预设自身或用户自建为 NULL）';

CREATE INDEX IF NOT EXISTS idx_ledger_category_ledger_preset
    ON public.ledger_category (ledger_id, system_preset_id)
    WHERE is_deleted = FALSE AND system_preset_id IS NOT NULL;

COMMIT;
