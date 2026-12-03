-- 补充完整账户类型预设明细（仅追加，不修改/删除已有数据，可幂等重复执行）
-- 图标暂不设置（icon = ''），后续可在后台统一配置

SELECT setval(
    pg_get_serial_sequence('public.ledger_account_type', 'id'),
    COALESCE((SELECT MAX(id) FROM public.ledger_account_type), 1),
    true
);

WITH seed_account_types (
    parent_id,
    ancestors,
    type_code,
    type_name,
    subtitle,
    icon_color,
    icon_bg_color,
    account_nature,
    is_credit,
    need_card_no,
    default_include_net_worth,
    sort_order,
    remark
) AS (
    VALUES
        -- ==================== 1. 移动支付 / 常用 (parent_id = 1) ====================
        (1, '0,1', 'E_CNY',             '数字人民币',     '数字人民币钱包 · 软硬钱包',   '#DC2626', '#FEF2F2', 1, false, false, true,  4,  '央行数字人民币钱包'),
        (1, '0,1', 'DOUYIN_PAY',        '抖音支付',       '抖音零钱与直播消费',          '#111827', '#F3F4F6', 1, false, false, true,  5,  '抖音钱包及零钱余额'),
        (1, '0,1', 'JD_PAY',            '京东钱包',       '京东小金库与钱包余额',        '#E11D48', '#FFF1F2', 1, false, false, true,  6,  '京东支付钱包与小金库'),
        (1, '0,1', 'APPLE_PAY',         'Apple Pay',      '绑定银行卡与交通卡闪付',      '#334155', '#F1F5F9', 1, false, false, true,  7,  'Apple Pay 闪付账户'),

        -- ==================== 2. 银行卡 / 储蓄账户 (parent_id = 2) ====================
        (2, '0,2', 'TIME_DEPOSIT',      '定期存款',       '银行定期存单与大额存单',      '#0F766E', '#F0FDFA', 1, false, true,  true,  4,  '定期存款、整存整取及大额存单'),
        (2, '0,2', 'HOUSING_FUND',      '公积金账户',     '住房公积金余额与缴存',        '#0284C7', '#F0F9FF', 1, false, false, true,  5,  '个人住房公积金账户'),
        (2, '0,2', 'MEDICAL_INSURANCE', '医保个人账户',   '医保卡个人账户余额',          '#059669', '#ECFDF5', 1, false, false, true,  6,  '职工医保个人账户余额'),
        (2, '0,2', 'CAMPUS_BUS_CARD',   '校园卡 / 交通卡', '地铁公交卡、食堂饭卡',       '#0891B2', '#ECFEFF', 1, false, false, true,  7,  '交通一卡通、校园卡及食堂饭卡'),
        (2, '0,2', 'FOREIGN_CURRENCY',  '外币账户',       '美元、港币、欧元等外币储蓄',  '#4F46E5', '#EEF2FF', 1, false, true,  true,  8,  '多币种外币储蓄与现汇账户'),

        -- ==================== 3. 信用卡 / 信用账户 (parent_id = 3) ====================
        (3, '0,3', 'HUABEI',            '支付宝花呗',     '先享后付信用消费',            '#2563EB', '#EFF6FF', 2, true,  false, true,  30, '支付宝花呗信用消费账户'),
        (3, '0,3', 'JD_BAITIAO',        '京东白条',       '白条分期与信用消费',          '#E11D48', '#FFF1F2', 2, true,  false, true,  40, '京东白条信用消费账户'),
        (3, '0,3', 'WECHAT_FENFU',      '微信分付',       '微信信用消费额度',            '#16A34A', '#F0FDF4', 2, true,  false, true,  50, '微信分付信用账户'),
        (3, '0,3', 'CONSUMER_LOAN',     '消费分期 / 借呗', '借呗、微粒贷等信用借款',     '#D97706', '#FFFBEB', 2, true,  false, true,  60, '消费信用贷、借呗、微粒贷等负债'),
        (3, '0,3', 'MORTGAGE_LOAN',     '房贷 / 车贷',    '按揭贷款与长期负债',          '#B91C1C', '#FEF2F2', 2, true,  false, true,  70, '住房按揭贷款、汽车贷款等长期负债'),

        -- ==================== 4. 理财金融 / 投资 (parent_id = 4) ====================
        (4, '0,4', 'GOLD_ASSET',        '黄金 / 贵金属',  '积存金、实物黄金与黄金 ETF',  '#CA8A04', '#FEFCE8', 1, false, false, true,  6,  '银行积存金、黄金 ETF 及实物黄金'),
        (4, '0,4', 'BOND_ACCOUNT',      '债券 / 国债',    '国债逆回购、可转债与债券',    '#0D9488', '#F0FDFA', 1, false, false, true,  7,  '国债、可转债及固定收益债券资产'),
        (4, '0,4', 'PENSION_ACCOUNT',   '个人养老金',     '个人养老金专户与商业养老',    '#7C3AED', '#F5F3FF', 1, false, false, true,  8,  '个人养老金资金账户'),
        (4, '0,4', 'CRYPTO_ASSET',      '数字资产',       '虚拟资产与链上钱包',          '#6366F1', '#EEF2FF', 1, false, false, false, 9,  '数字货币或链上资产账户'),

        -- ==================== 5. 现金账户 / 其他 (parent_id = 5) ====================
        (5, '0,5', 'REIMBURSEMENT',      '报销账户',       '待公司报销垫付款项',          '#0284C7', '#F0F9FF', 1, false, false, true,  5,  '差旅与公务垫付待报销应收款'),
        (5, '0,5', 'DEPOSIT_ESCROW',     '押金 / 保证金',  '租房押金与可退保证金',        '#D97706', '#FFFBEB', 1, false, false, true,  6,  '租房押金、租赁押金等可退还资金'),
        (5, '0,5', 'MEMBERSHIP_BALANCE', '会员储值卡',     '理发、健身、商超储值余额',    '#9333EA', '#FAF5FF', 1, false, false, true,  7,  '线下门店与商超会员充值余额'),
        (5, '0,5', 'VIRTUAL_COUPON',     '积分 / 礼券',    '平台积分、E卡与购物券',       '#64748B', '#F8FAFC', 3, false, false, false, 8,  '各类积分、优惠券及虚拟权益')
)
INSERT INTO public.ledger_account_type (
    parent_id,
    ancestors,
    level,
    type_code,
    type_name,
    subtitle,
    icon,
    icon_type,
    icon_color,
    icon_bg_color,
    account_nature,
    is_credit,
    need_card_no,
    default_include_net_worth,
    is_selectable,
    sort_order,
    is_system,
    status,
    remark,
    is_deleted,
    is_pinned
)
SELECT
    s.parent_id,
    s.ancestors,
    2,
    s.type_code,
    s.type_name,
    s.subtitle,
    '',
    'svg',
    s.icon_color,
    s.icon_bg_color,
    s.account_nature,
    s.is_credit,
    s.need_card_no,
    s.default_include_net_worth,
    true,
    s.sort_order,
    true,
    1,
    s.remark,
    false,
    false
FROM seed_account_types s
WHERE NOT EXISTS (
    SELECT 1
    FROM public.ledger_account_type t
    WHERE t.is_deleted = false
      AND (t.type_code = s.type_code OR (t.parent_id = s.parent_id AND t.type_name = s.type_name))
);
