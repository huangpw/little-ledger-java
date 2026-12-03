-- ============================================================
-- 已有 ledger_record_ai_log 表升级脚本（PostgreSQL，可重复执行）
-- AI 草稿保留可空识别结果；保存正式流水时由业务事务校验并转换。
-- ============================================================
BEGIN;

ALTER TABLE public.ledger_record_ai_log
    ADD COLUMN IF NOT EXISTS include_in_total BOOLEAN;

COMMENT ON COLUMN public.ledger_record_ai_log.include_in_total
    IS '是否计入月度总收支；NULL 表示沿用分类配置';

-- 沿用已有“修改”按钮的角色授权，增加“保存记账”接口权限。
UPDATE public.base_sys_menu
SET perms = concat_ws(',', NULLIF(perms, ''), 'ledger:record-ai-log:adopt'), update_time = NOW()
WHERE type = 2
  AND 'ledger:record-ai-log:update' = ANY(string_to_array(perms, ','))
  AND NOT ('ledger:record-ai-log:adopt' = ANY(string_to_array(perms, ',')));

COMMIT;

-- 保存 ledger_record 时的字段对应关系：
-- recognized_amount       -> amount（必须 > 0）
-- matched_category_id     -> category_id（必须已选择有效分类）
-- matched_account_id      -> account_id（必须已选择所属用户的有效账户）
-- recognized_time         -> record_time（为空时由业务层确定时间）
-- recognized_date         -> record_date（为空时按业务时区从 record_time 计算）
-- recognized_remark       -> remark
-- include_in_total        -> include_in_total（NULL 时沿用分类配置）
-- image_url               -> attachment_urls（JSONB 数组）
-- source_type 固定写 ai_ocr；parent_category_id 和 balance_after 由正式流水服务计算。
-- 流水插入成功后，在同一业务事务内回填 record_id 和 is_adopted = TRUE。
