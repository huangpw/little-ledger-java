-- 字典库补充（PostgreSQL，2026-12-04）
-- 依据：现有心愿使用 category_code = 'digital'，但字典尚无对应明细；
--       ledger_dict.sql 已定义 wish_tag 及 12 条明细，当前数据库尚未初始化。
-- 仅补充不存在的类型和明细，保留现有名称、排序和业务数据，可重复执行。
-- wish_tag 当前尚未接入前端表单；本脚本只补齐已定义的字典基础数据。
-- 不恢复已停用的 font 图标类型，继续保留 SVG链接、图片链接两项。

BEGIN;

-- 防止并发执行本补丁时重复插入。
LOCK TABLE public.dict_type, public.dict_info IN SHARE ROW EXCLUSIVE MODE;

INSERT INTO public.dict_type (name, key, create_time, update_time)
SELECT v.name, v.key, NOW(), NOW()
FROM (VALUES
    ('心愿所属分类', 'wish_category'),
    ('心愿标签', 'wish_tag')
) AS v(name, key)
WHERE NOT EXISTS (
    SELECT 1 FROM public.dict_type dt WHERE dt.key = v.key
);

INSERT INTO public.dict_info
    (type_id, name, value, order_num, remark, parent_id, create_time, update_time)
SELECT dt.id, v.name, v.value, v.order_num, v.remark, NULL, NOW(), NOW()
FROM (VALUES
    ('wish_category', '数码产品', 'digital', 70,
        '兼容现有心愿分类编码及旧版建表默认值；digital_3c（数码3C）保持不变'),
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
JOIN public.dict_type dt ON dt.key = v.type_key
WHERE NOT EXISTS (
    SELECT 1 FROM public.dict_info di
    WHERE di.type_id = dt.id AND di.value = v.value
);

-- 执行后可查看补齐结果：应包含 digital 及 12 条心愿标签。
SELECT dt.key, dt.name AS dict_name, di.name, di.value, di.order_num
FROM public.dict_type dt
JOIN public.dict_info di ON di.type_id = dt.id
WHERE dt.key = 'wish_tag'
   OR (dt.key = 'wish_category' AND di.value = 'digital')
ORDER BY dt.key, di.order_num, di.id;

COMMIT;
