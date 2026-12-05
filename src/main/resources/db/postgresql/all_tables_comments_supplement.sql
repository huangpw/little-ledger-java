-- 补全数据库 public 模式下所有缺失的表注释与字段注释（幂等可执行）
BEGIN;

-- =====================================================================
-- 1. 系统表与业务表主键 id 注释
-- =====================================================================
COMMENT ON COLUMN public.base_sys_conf.id IS '主键ID';
COMMENT ON COLUMN public.base_sys_department.id IS '主键ID';
COMMENT ON COLUMN public.base_sys_log.id IS '主键ID';
COMMENT ON COLUMN public.base_sys_menu.id IS '主键ID';
COMMENT ON COLUMN public.base_sys_param.id IS '主键ID';
COMMENT ON COLUMN public.base_sys_role.id IS '主键ID';
COMMENT ON COLUMN public.base_sys_role_department.id IS '主键ID';
COMMENT ON COLUMN public.base_sys_role_menu.id IS '主键ID';
COMMENT ON COLUMN public.base_sys_user.id IS '主键ID';
COMMENT ON COLUMN public.base_sys_user_role.id IS '主键ID';
COMMENT ON COLUMN public.dict_info.id IS '主键ID';
COMMENT ON COLUMN public.dict_type.id IS '主键ID';
COMMENT ON COLUMN public.leaf_alloc.id IS '主键ID';
COMMENT ON COLUMN public.ledger_ai_prompt.id IS '主键ID';
COMMENT ON COLUMN public.plugin_info.id IS '主键ID';
COMMENT ON COLUMN public.recycle_data.id IS '主键ID';
COMMENT ON COLUMN public.space_info.id IS '主键ID';
COMMENT ON COLUMN public.space_type.id IS '主键ID';
COMMENT ON COLUMN public.task_info.id IS '主键ID';
COMMENT ON COLUMN public.task_log.id IS '主键ID';
COMMENT ON COLUMN public.user_address.id IS '主键ID';
COMMENT ON COLUMN public.user_info.id IS '主键ID';
COMMENT ON COLUMN public.user_wx.id IS '主键ID';

-- =====================================================================
-- 2. 拾账记业务表缺失字段注释
-- =====================================================================
COMMENT ON COLUMN public.ledger_account.user_type IS '归属用户类型（ADMIN=后台用户，APP=移动端用户）';

COMMENT ON COLUMN public.ledger_account_type.user_id IS '所属用户ID（0为系统默认类型）';
COMMENT ON COLUMN public.ledger_account_type.ledger_id IS '所属账本ID（0为全局）';
COMMENT ON COLUMN public.ledger_account_type.user_type IS '归属用户类型（ADMIN=后台用户，APP=移动端用户）';

COMMENT ON COLUMN public.ledger_book.id IS '主键ID';
COMMENT ON COLUMN public.ledger_book.name IS '家庭账本名称';
COMMENT ON COLUMN public.ledger_book.currency_code IS '账本默认币种代码（如CNY）';
COMMENT ON COLUMN public.ledger_book.timezone IS '账本默认时区（如Asia/Shanghai）';
COMMENT ON COLUMN public.ledger_book.status IS '账本状态（active=正常，archived=已归档）';
COMMENT ON COLUMN public.ledger_book.revision IS '乐观锁版本号（并发更新递增）';
COMMENT ON COLUMN public.ledger_book.created_at IS '创建时间';
COMMENT ON COLUMN public.ledger_book.updated_at IS '最后更新时间';

COMMENT ON COLUMN public.ledger_category.user_type IS '归属用户类型（ADMIN=后台用户，APP=移动端用户）';
COMMENT ON COLUMN public.ledger_record.user_type IS '归属用户类型（ADMIN=后台用户，APP=移动端用户）';
COMMENT ON COLUMN public.ledger_record_ai_log.user_type IS '归属用户类型（ADMIN=后台用户，APP=移动端用户）';
COMMENT ON COLUMN public.ledger_reminder.user_type IS '归属用户类型（ADMIN=后台用户，APP=移动端用户）';
COMMENT ON COLUMN public.ledger_transfer.user_type IS '归属用户类型（ADMIN=后台用户，APP=移动端用户）';

COMMENT ON COLUMN public.ledger_wish.wish_tag IS '心愿标签编码（关联字典 wish_tag）';
COMMENT ON COLUMN public.ledger_wish.user_type IS '归属用户类型（ADMIN=后台用户，APP=移动端用户）';

COMMENT ON COLUMN public.ledger_wish_ai_record.user_type IS '归属用户类型（ADMIN=后台用户，APP=移动端用户）';

COMMENT ON COLUMN public.ledger_wish_link.ledger_id IS '所属账本ID（0为个人全局）';
COMMENT ON COLUMN public.ledger_wish_link.user_type IS '归属用户类型（ADMIN=后台用户，APP=移动端用户）';
COMMENT ON COLUMN public.ledger_wish_link.is_deleted IS '逻辑删除标记';
COMMENT ON COLUMN public.ledger_wish_link.created_at IS '创建时间';
COMMENT ON COLUMN public.ledger_wish_link.updated_at IS '最后更新时间';

COMMENT ON COLUMN public.ledger_wish_vault.user_type IS '归属用户类型（ADMIN=后台用户，APP=移动端用户）';

-- =====================================================================
-- 3. Quartz 定时任务表（11 张表）表注释及全部字段注释
-- =====================================================================
COMMENT ON TABLE public.qrtz_blob_triggers IS 'Quartz定时任务-Blob触发器存储表';
COMMENT ON COLUMN public.qrtz_blob_triggers.sched_name IS '调度器名称';
COMMENT ON COLUMN public.qrtz_blob_triggers.trigger_name IS '触发器名称';
COMMENT ON COLUMN public.qrtz_blob_triggers.trigger_group IS '触发器所属分组';
COMMENT ON COLUMN public.qrtz_blob_triggers.blob_data IS '持久化触发器二进制数据';

COMMENT ON TABLE public.qrtz_calendars IS 'Quartz定时任务-日历配置表';
COMMENT ON COLUMN public.qrtz_calendars.sched_name IS '调度器名称';
COMMENT ON COLUMN public.qrtz_calendars.calendar_name IS '日历名称';
COMMENT ON COLUMN public.qrtz_calendars.calendar IS '序列化日历对象数据';

COMMENT ON TABLE public.qrtz_cron_triggers IS 'Quartz定时任务-Cron表达式触发器表';
COMMENT ON COLUMN public.qrtz_cron_triggers.sched_name IS '调度器名称';
COMMENT ON COLUMN public.qrtz_cron_triggers.trigger_name IS '触发器名称';
COMMENT ON COLUMN public.qrtz_cron_triggers.trigger_group IS '触发器所属分组';
COMMENT ON COLUMN public.qrtz_cron_triggers.cron_expression IS 'Cron定时表达式';
COMMENT ON COLUMN public.qrtz_cron_triggers.time_zone_id IS '时区标识';

COMMENT ON TABLE public.qrtz_fired_triggers IS 'Quartz定时任务-已触发任务运行状态表';
COMMENT ON COLUMN public.qrtz_fired_triggers.sched_name IS '调度器名称';
COMMENT ON COLUMN public.qrtz_fired_triggers.entry_id IS '触发实例唯一ID';
COMMENT ON COLUMN public.qrtz_fired_triggers.trigger_name IS '触发器名称';
COMMENT ON COLUMN public.qrtz_fired_triggers.trigger_group IS '触发器所属分组';
COMMENT ON COLUMN public.qrtz_fired_triggers.instance_name IS '调度器实例名称';
COMMENT ON COLUMN public.qrtz_fired_triggers.fired_time IS '实际触发时间戳（毫秒）';
COMMENT ON COLUMN public.qrtz_fired_triggers.sched_time IS '计划触发时间戳（毫秒）';
COMMENT ON COLUMN public.qrtz_fired_triggers.priority IS '任务优先级';
COMMENT ON COLUMN public.qrtz_fired_triggers.state IS '触发状态（ACQUIRED/EXECUTING/BLOCKED等）';
COMMENT ON COLUMN public.qrtz_fired_triggers.job_name IS '关联任务名称';
COMMENT ON COLUMN public.qrtz_fired_triggers.job_group IS '关联任务分组';
COMMENT ON COLUMN public.qrtz_fired_triggers.is_nonconcurrent IS '是否禁止并发执行';
COMMENT ON COLUMN public.qrtz_fired_triggers.requests_recovery IS '故障恢复时是否重新执行';

COMMENT ON TABLE public.qrtz_job_details IS 'Quartz定时任务-任务详情定义表';
COMMENT ON COLUMN public.qrtz_job_details.sched_name IS '调度器名称';
COMMENT ON COLUMN public.qrtz_job_details.job_name IS '任务名称';
COMMENT ON COLUMN public.qrtz_job_details.job_group IS '任务所属分组';
COMMENT ON COLUMN public.qrtz_job_details.description IS '任务描述说明';
COMMENT ON COLUMN public.qrtz_job_details.job_class_name IS '任务实现类全限定名';
COMMENT ON COLUMN public.qrtz_job_details.is_durable IS '无关联触发器时是否持久化保留';
COMMENT ON COLUMN public.qrtz_job_details.is_nonconcurrent IS '是否禁止并发执行';
COMMENT ON COLUMN public.qrtz_job_details.is_update_data IS '执行后是否更新JobDataMap';
COMMENT ON COLUMN public.qrtz_job_details.requests_recovery IS '故障恢复时是否重新执行';
COMMENT ON COLUMN public.qrtz_job_details.job_data IS '任务参数JobDataMap二进制数据';

COMMENT ON TABLE public.qrtz_locks IS 'Quartz定时任务-集群悲观锁表';
COMMENT ON COLUMN public.qrtz_locks.sched_name IS '调度器名称';
COMMENT ON COLUMN public.qrtz_locks.lock_name IS '悲观锁名称（如TRIGGER_ACCESS/STATE_ACCESS）';

COMMENT ON TABLE public.qrtz_paused_trigger_grps IS 'Quartz定时任务-已暂停触发器组表';
COMMENT ON COLUMN public.qrtz_paused_trigger_grps.sched_name IS '调度器名称';
COMMENT ON COLUMN public.qrtz_paused_trigger_grps.trigger_group IS '已暂停的触发器分组名称';

COMMENT ON TABLE public.qrtz_scheduler_state IS 'Quartz定时任务-调度器实例状态表';
COMMENT ON COLUMN public.qrtz_scheduler_state.sched_name IS '调度器名称';
COMMENT ON COLUMN public.qrtz_scheduler_state.instance_name IS '调度器节点实例名称';
COMMENT ON COLUMN public.qrtz_scheduler_state.last_checkin_time IS '上次心跳检入时间戳（毫秒）';
COMMENT ON COLUMN public.qrtz_scheduler_state.checkin_interval IS '心跳检入间隔（毫秒）';

COMMENT ON TABLE public.qrtz_simple_triggers IS 'Quartz定时任务-简单触发器表';
COMMENT ON COLUMN public.qrtz_simple_triggers.sched_name IS '调度器名称';
COMMENT ON COLUMN public.qrtz_simple_triggers.trigger_name IS '触发器名称';
COMMENT ON COLUMN public.qrtz_simple_triggers.trigger_group IS '触发器所属分组';
COMMENT ON COLUMN public.qrtz_simple_triggers.repeat_count IS '重复执行总次数（-1表示无限次）';
COMMENT ON COLUMN public.qrtz_simple_triggers.repeat_interval IS '重复执行间隔（毫秒）';
COMMENT ON COLUMN public.qrtz_simple_triggers.times_triggered IS '已触发执行次数';

COMMENT ON TABLE public.qrtz_simprop_triggers IS 'Quartz定时任务-属性型触发器表';
COMMENT ON COLUMN public.qrtz_simprop_triggers.sched_name IS '调度器名称';
COMMENT ON COLUMN public.qrtz_simprop_triggers.trigger_name IS '触发器名称';
COMMENT ON COLUMN public.qrtz_simprop_triggers.trigger_group IS '触发器所属分组';
COMMENT ON COLUMN public.qrtz_simprop_triggers.str_prop_1 IS '字符串类型扩展属性1';
COMMENT ON COLUMN public.qrtz_simprop_triggers.str_prop_2 IS '字符串类型扩展属性2';
COMMENT ON COLUMN public.qrtz_simprop_triggers.str_prop_3 IS '字符串类型扩展属性3';
COMMENT ON COLUMN public.qrtz_simprop_triggers.int_prop_1 IS '整型扩展属性1';
COMMENT ON COLUMN public.qrtz_simprop_triggers.int_prop_2 IS '整型扩展属性2';
COMMENT ON COLUMN public.qrtz_simprop_triggers.long_prop_1 IS '长整型扩展属性1';
COMMENT ON COLUMN public.qrtz_simprop_triggers.long_prop_2 IS '长整型扩展属性2';
COMMENT ON COLUMN public.qrtz_simprop_triggers.dec_prop_1 IS '小数类型扩展属性1';
COMMENT ON COLUMN public.qrtz_simprop_triggers.dec_prop_2 IS '小数类型扩展属性2';
COMMENT ON COLUMN public.qrtz_simprop_triggers.bool_prop_1 IS '布尔类型扩展属性1';
COMMENT ON COLUMN public.qrtz_simprop_triggers.bool_prop_2 IS '布尔类型扩展属性2';

COMMENT ON TABLE public.qrtz_triggers IS 'Quartz定时任务-触发器基础信息表';
COMMENT ON COLUMN public.qrtz_triggers.sched_name IS '调度器名称';
COMMENT ON COLUMN public.qrtz_triggers.trigger_name IS '触发器名称';
COMMENT ON COLUMN public.qrtz_triggers.trigger_group IS '触发器所属分组';
COMMENT ON COLUMN public.qrtz_triggers.job_name IS '关联任务名称';
COMMENT ON COLUMN public.qrtz_triggers.job_group IS '关联任务分组';
COMMENT ON COLUMN public.qrtz_triggers.description IS '触发器描述说明';
COMMENT ON COLUMN public.qrtz_triggers.next_fire_time IS '下次计划触发时间戳（毫秒）';
COMMENT ON COLUMN public.qrtz_triggers.prev_fire_time IS '上次触发时间戳（毫秒）';
COMMENT ON COLUMN public.qrtz_triggers.priority IS '触发器优先级';
COMMENT ON COLUMN public.qrtz_triggers.trigger_state IS '当前触发器状态（WAITING/PAUSED/ACQUIRED等）';
COMMENT ON COLUMN public.qrtz_triggers.trigger_type IS '触发器类型（CRON/SIMPLE/BLOB等）';
COMMENT ON COLUMN public.qrtz_triggers.start_time IS '生效开始时间戳（毫秒）';
COMMENT ON COLUMN public.qrtz_triggers.end_time IS '失效结束时间戳（毫秒）';
COMMENT ON COLUMN public.qrtz_triggers.calendar_name IS '关联日历名称';
COMMENT ON COLUMN public.qrtz_triggers.misfire_instr IS '错过触发补偿策略编码';
COMMENT ON COLUMN public.qrtz_triggers.job_data IS '触发器参数JobDataMap二进制数据';

COMMIT;
