-- ============================================================
-- 账本表 ledger_book 追加“系统预设”字段（幂等，PostgreSQL）
-- ============================================================
BEGIN;

ALTER TABLE public.ledger_book
    ADD COLUMN IF NOT EXISTS is_system BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN public.ledger_book.is_system IS '是否为系统预设账本（true=系统预设，false=用户自建）';

COMMIT;
