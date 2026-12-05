-- ============================================================
-- 消息业务表（ledger_message / ledger_message_user）追加 ledger_id 升级脚本（幂等，PostgreSQL）
-- 说明：
--   0  = 全局/平台级消息（不归属特定账本）
--   >0 = 归属指定账本（对应 public.ledger_book.id）
-- ============================================================
BEGIN;

-- 1. 消息管理表追加 ledger_id
ALTER TABLE public.ledger_message
    ADD COLUMN IF NOT EXISTS ledger_id BIGINT NOT NULL DEFAULT 0;

COMMENT ON COLUMN public.ledger_message.ledger_id IS '所属账本ID（0表示全局/平台消息，>0对应 ledger_book.id）';

CREATE INDEX IF NOT EXISTS idx_ledger_message_book_scope
    ON public.ledger_message (ledger_id, publish_status, publish_time DESC)
    WHERE is_deleted = FALSE;

-- 2. 消息与用户阅读状态关联表追加 ledger_id
ALTER TABLE public.ledger_message_user
    ADD COLUMN IF NOT EXISTS ledger_id BIGINT NOT NULL DEFAULT 0;

COMMENT ON COLUMN public.ledger_message_user.ledger_id IS '所属账本ID（0表示全局/平台消息，>0对应 ledger_book.id）';

-- 同步历史阅读记录的 ledger_id（从主表 ledger_message 回填）
UPDATE public.ledger_message_user u
SET ledger_id = m.ledger_id
FROM public.ledger_message m
WHERE u.message_id = m.id
  AND u.ledger_id = 0
  AND m.ledger_id <> 0;

CREATE INDEX IF NOT EXISTS idx_ledger_message_user_book_scope
    ON public.ledger_message_user (ledger_id, user_id, is_read, message_id DESC)
    WHERE is_deleted = FALSE;

COMMIT;
