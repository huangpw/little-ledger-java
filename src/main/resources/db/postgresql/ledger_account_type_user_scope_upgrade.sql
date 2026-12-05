-- ============================================================
-- 账户类型表追加 user_id 与按用户唯一索引升级脚本（幂等，PostgreSQL）
-- 目的：支持新用户注册后复制系统预设账户类型（user_id = 新用户ID，is_system = FALSE），
--       并纳入后端 DataScopeHelper（按 base_sys_user.id）数据权限隔离。
-- ============================================================
BEGIN;

-- 1. 追加 user_id 字段（0 表示系统预设，>0 表示归属具体系统用户 base_sys_user.id）
ALTER TABLE public.ledger_account_type
    ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 0;

COMMENT ON COLUMN public.ledger_account_type.user_id IS '所属用户ID（0表示系统预设，>0对应 base_sys_user.id）';

-- 2. 将原有全局唯一索引 uk_account_type_code 替换为按 (user_id, type_code) 唯一
DROP INDEX IF EXISTS public.uk_account_type_code;

CREATE UNIQUE INDEX IF NOT EXISTS uk_account_type_user_code
    ON public.ledger_account_type (user_id, type_code)
    WHERE is_deleted = FALSE;

-- 3. 新增按用户与树父级排序的复合索引
CREATE INDEX IF NOT EXISTS idx_account_type_user_parent_sort
    ON public.ledger_account_type (user_id, parent_id, sort_order)
    WHERE is_deleted = FALSE;

COMMIT;
