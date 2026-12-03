-- ============================================================
-- 记账管理 - 全部字典库初始化脚本（幂等，PostgreSQL）
-- 字典编码统一不带 ledger_ 前缀
-- ============================================================
BEGIN;

-- 1. 字典类型（不存在则插入）
INSERT INTO dict_type (name, key, create_time, update_time)
SELECT v.name, v.key, NOW(), NOW()
FROM (
	VALUES
		('图标适用场景', 'icon_scene'),
		('图标分组标签', 'icon_group'),
		('图标类型', 'icon_type'),
		('通用状态', 'status'),
		('账户性质', 'account_nature'),
		('账户类型层级', 'account_type_level'),
		('币种', 'currency_code'),
		('收支方向', 'direction'),
		('分类节点类型', 'category_node_type'),
		('记账录入来源', 'record_source_type'),
		('转账类型', 'transfer_type'),
		('提醒重复周期', 'reminder_repeat_mode'),
		('提醒提示音', 'reminder_sound_code'),
		('消息类型', 'msg_type'),
		('消息发送范围', 'msg_target_scope'),
		('消息跳转方式', 'msg_jump_type'),
		('消息发布状态', 'msg_publish_status'),
		('心愿状态', 'wish_status'),
		('心愿优先级别', 'wish_priority_level'),
		('心愿添加来源', 'wish_source_type'),
		('心愿储蓄模式', 'wish_plan_mode'),
		('金库流向', 'wish_vault_direction'),
		('金库资金来源', 'wish_vault_source_type'),
		('AI识物状态', 'wish_ai_status'),
		('计入总收支', 'include_in_total'),
		('角色数据权限', 'role_data_scope'),
		('心愿标签', 'wish_tag')
) AS v(name, key)
WHERE NOT EXISTS (
	SELECT 1 FROM dict_type dt WHERE dt.key = v.key
);

-- 2. 字典明细（按 type_id + value 幂等插入）
INSERT INTO dict_info (type_id, name, value, order_num, remark, parent_id, create_time, update_time)
SELECT dt.id, v.name, v.value, v.order_num, v.remark, NULL, NOW(), NOW()
FROM (
	VALUES
		-- icon_scene
		('icon_scene', '支出', 'expense', 10, ''),
		('icon_scene', '收入', 'income', 20, ''),
		('icon_scene', '账户', 'account', 30, ''),
		('icon_scene', '通用', 'common', 40, ''),

		-- icon_group
		('icon_group', '餐饮', '餐饮', 10, ''),
		('icon_group', '交通', '交通', 20, ''),
		('icon_group', '购物', '购物', 30, ''),
		('icon_group', '娱乐', '娱乐', 40, ''),
		('icon_group', '居家', '居家', 50, ''),
		('icon_group', '医疗', '医疗', 60, ''),
		('icon_group', '学习', '学习', 70, ''),
		('icon_group', '工作', '工作', 80, ''),
		('icon_group', '投资', '投资', 90, ''),
		('icon_group', '金融', '金融', 100, ''),
		('icon_group', '其他', '其他', 110, ''),

		-- icon_type（顺序：图片链接 -> SVG -> 字体图标）
		('icon_type', '图片链接', 'url', 10, ''),
		('icon_type', 'SVG', 'svg', 20, ''),
		('icon_type', '字体图标', 'font', 30, ''),

		-- status
		('status', '启用', '1', 10, ''),
		('status', '停用', '0', 20, ''),

		-- account_nature
		('account_nature', '资产类', '1', 10, '储蓄/流动资产'),
		('account_nature', '负债类', '2', 20, '待还负债/账单'),
		('account_nature', '其他', '3', 30, '其他类型账户'),

		-- account_type_level
		('account_type_level', '大类', '1', 10, ''),
		('account_type_level', '明细', '2', 20, ''),
		('account_type_level', '子类', '3', 30, ''),

		-- currency_code
		('currency_code', 'CNY (人民币)', 'CNY', 10, ''),
		('currency_code', 'USD (美元)', 'USD', 20, ''),
		('currency_code', 'HKD (港币)', 'HKD', 30, ''),
		('currency_code', 'TWD (新台币)', 'TWD', 40, ''),
		('currency_code', 'EUR (欧元)', 'EUR', 50, ''),
		('currency_code', 'JPY (日元)', 'JPY', 60, ''),

		-- direction
		('direction', '支出', '1', 10, ''),
		('direction', '收入', '2', 20, ''),

		-- category_node_type
		('category_node_type', '目录', '1', 10, ''),
		('category_node_type', '大类', '2', 20, ''),
		('category_node_type', '明细', '3', 30, ''),

		-- record_source_type
		('record_source_type', '手动记账', 'manual', 10, ''),
		('record_source_type', 'AI 识图', 'ai_ocr', 20, ''),
		('record_source_type', '快捷指令', 'shortcut', 30, ''),
		('record_source_type', '批量导入', 'import', 40, ''),
		('record_source_type', '周期账单', 'recurring', 50, ''),

		-- transfer_type
		('transfer_type', '内部互转', 'self_transfer', 10, '本人名下不同账户之间互转'),
		('transfer_type', '信用卡还款', 'credit_repay', 20, '本人账户向信用卡/信用账户还款'),
		('transfer_type', '他人转入', 'transfer_in', 30, '他人转入到本人账户'),
		('transfer_type', '转出给他人', 'transfer_out', 40, '本人账户转出给他人'),
		('transfer_type', '借入资金', 'borrow_in', 50, '向他人借入资金转入本人账户'),
		('transfer_type', '借出资金', 'lend_out', 60, '从本人账户借出资金给他人'),

		-- reminder_repeat_mode
		('reminder_repeat_mode', '每天', 'daily', 10, '每日提醒'),
		('reminder_repeat_mode', '仅工作日', 'workdays', 20, '周一至周五提醒'),
		('reminder_repeat_mode', '仅周末', 'weekends', 30, '周六日提醒'),
		('reminder_repeat_mode', '自定义', 'custom', 40, '自定义生效星期'),

		-- reminder_sound_code
		('reminder_sound_code', '清脆水滴', 'water_drop', 10, ''),
		('reminder_sound_code', '清泉石上', 'spring_stone', 20, ''),
		('reminder_sound_code', '林间微风', 'forest_breeze', 30, ''),
		('reminder_sound_code', '仅震动', 'vibrate_only', 40, ''),

		-- msg_type
		('msg_type', '预算提醒', 'budget_remind', 10, ''),
		('msg_type', '记账提醒', 'record_remind', 20, ''),
		('msg_type', '成就解锁', 'achievement', 30, ''),
		('msg_type', '每周简报', 'weekly_report', 40, ''),
		('msg_type', '系统通知', 'system', 50, ''),

		-- msg_target_scope
		('msg_target_scope', '指定用户', '1', 10, ''),
		('msg_target_scope', '全员广播', '2', 20, ''),

		-- msg_jump_type
		('msg_jump_type', '不跳转', 'none', 10, ''),
		('msg_jump_type', '普通页', 'page', 20, 'navigateTo'),
		('msg_jump_type', 'Tab页', 'tab', 30, 'switchTab'),
		('msg_jump_type', '外链H5', 'webview', 40, ''),

		-- msg_publish_status
		('msg_publish_status', '草稿', '0', 10, ''),
		('msg_publish_status', '已发布', '1', 20, ''),
		('msg_publish_status', '已撤回', '2', 30, ''),

		-- wish_status
		('wish_status', '想要', '1', 10, ''),
		('wish_status', '对比中', '2', 20, ''),
		('wish_status', '进行中', '3', 30, ''),
		('wish_status', '已存满', '4', 40, ''),
		('wish_status', '已圆梦', '5', 50, ''),
		('wish_status', '已取消', '6', 60, ''),

		-- wish_priority_level
		('wish_priority_level', '高优先级', '1', 10, '优先存入结余'),
		('wish_priority_level', '日常心愿', '2', 20, '稳定匀速定投'),
		('wish_priority_level', '长远梦想', '3', 30, '随缘零钱积累'),

		-- wish_source_type
		('wish_source_type', '手动添加', 'manual', 10, ''),
		('wish_source_type', '链接识别', 'link_parse', 20, ''),
		('wish_source_type', 'AI识物', 'ai_photo', 30, ''),

		-- wish_plan_mode
		('wish_plan_mode', '按月定存', 'monthly', 10, '按月结余定存'),
		('wish_plan_mode', '目标日期', 'target_date', 20, '设定目标日期'),

		-- wish_vault_direction
		('wish_vault_direction', '存入金库', '1', 10, ''),
		('wish_vault_direction', '金库转出', '2', 20, ''),

		-- wish_vault_source_type
		('wish_vault_source_type', '手动操作', 'manual', 10, '手动存入/转出'),
		('wish_vault_source_type', '创建启动金', 'initial', 20, ''),
		('wish_vault_source_type', '周结余自动划转', 'auto_surplus', 30, ''),
		('wish_vault_source_type', '每周定存自动存入', 'weekly_plan', 40, ''),

		-- wish_ai_status
		('wish_ai_status', '识别中', '0', 10, ''),
		('wish_ai_status', '识别成功', '1', 20, ''),
		('wish_ai_status', '识别失败', '2', 30, ''),

		-- include_in_total
		('include_in_total', '计入', '1', 10, ''),
		('include_in_total', '不计入', '0', 20, ''),

		-- role_data_scope
		('role_data_scope', '全部数据', '1', 10, '可查看和操作全部数据'),
		('role_data_scope', '部门及子部门数据', '2', 20, '可查看本部门及所有下级部门数据'),
		('role_data_scope', '本部门数据', '3', 30, '仅可查看本部门数据'),
		('role_data_scope', '本人数据', '4', 40, '仅可查看本人创建/归属数据'),
		('role_data_scope', '自定义部门数据', '5', 50, '按角色勾选的指定部门控制数据范围'),

		-- wish_tag
		('wish_tag', '居家改善', 'HOME_IMPROVEMENT', 1, '改善居住环境、提升生活舒适度'),
		('wish_tag', '桌面好物', 'DESK_ESSENTIALS', 2, '桌搭、办公设备、桌面收纳'),
		('wish_tag', '学习进修', 'LEARNING', 3, '课程、书籍、学习设备'),
		('wish_tag', '数码升级', 'DIGITAL_UPGRADE', 4, '手机、电脑、数码设备升级'),
		('wish_tag', '效率提升', 'PRODUCTIVITY', 5, '提高工作和生活效率'),
		('wish_tag', '生活品质', 'LIFESTYLE', 6, '提升日常生活体验'),
		('wish_tag', '运动健身', 'FITNESS', 7, '健身器材、运动装备'),
		('wish_tag', '兴趣爱好', 'HOBBY', 8, '摄影、音乐、游戏等'),
		('wish_tag', '户外出行', 'OUTDOOR', 9, '露营、旅行、户外用品'),
		('wish_tag', '自我奖励', 'SELF_REWARD', 10, '给自己的奖励'),
		('wish_tag', '收藏爱好', 'COLLECTION', 11, '收藏品、限量款'),
		('wish_tag', '节日礼物', 'GIFT', 12, '节日或生日礼物')
) AS v(type_key, name, value, order_num, remark)
JOIN dict_type dt ON dt.key = v.type_key
WHERE NOT EXISTS (
	SELECT 1
	FROM dict_info di
	WHERE di.type_id = dt.id AND di.value = v.value
);

COMMIT;
