-- 补充完整收支分类预设明细（仅追加，不修改/删除已有数据，可幂等重复执行）
-- 图标暂不设置（icon = ''），后续可在后台统一配置

SELECT setval(
    pg_get_serial_sequence('public.ledger_category', 'id'),
    COALESCE((SELECT MAX(id) FROM public.ledger_category), 1),
    true
);

WITH seed_categories (
    parent_id,
    ancestors,
    direction,
    category_code,
    category_name,
    badge_text,
    keywords,
    icon_color,
    icon_bg_color,
    is_pinned,
    is_fixed,
    sort_order,
    remark
) AS (
    VALUES
        -- ==================== 支出 -> 日常消费 (parent_id = 101) ====================
        (101, '0,1,101', 1, 'EXP_SNACK',        '零食饮品', '',        '奶茶,咖啡,星巴克,瑞幸,喜茶,霸王茶姬,零食,水果,蛋糕,面包,甜品', '#F59E0B', '#FFFBEB', false, false, 7,  '日常零食、水果、咖啡奶茶等消费'),
        (101, '0,1,101', 1, 'EXP_GROCERY',      '生鲜买菜', '',        '买菜,生鲜,菜市场,盒马,叮咚,朴朴,美团买菜,蔬菜,肉蛋奶',         '#16A34A', '#F0FDF4', false, false, 8,  '日常买菜、肉蛋奶、粮油调味等'),
        (101, '0,1,101', 1, 'EXP_UTILITY',      '水电燃气', '固定账单', '水费,电费,燃气费,天然气,暖气费,水电煤',                       '#0EA5E9', '#F0F9FF', false, true,  9,  '居家水、电、燃气、取暖等公共事业缴费'),
        (101, '0,1,101', 1, 'EXP_CAR',          '养车用车', '',        '加油,充电,停车费,高速费,ETC,洗车,保养,车险,违章',             '#2563EB', '#EFF6FF', false, false, 10, '私家车油电、停车、保养与过路费'),
        (101, '0,1,101', 1, 'EXP_HOUSEHOLD',    '家居百货', '',        '家居,家具,家电,日用品,收纳,床品,宜家,厨具',                   '#D97706', '#FFFBEB', false, false, 11, '家具家电、厨卫百货与居家用品'),

        -- ==================== 支出 -> 娱乐品质 (parent_id = 20203) ====================
        (20203, '0,1,20203', 1, 'EXP_TRAVEL',       '旅游度假', '',        '旅游,机票,酒店,民宿,景点门票,高铁,携程,飞猪,出游',             '#0891B2', '#ECFEFF', false, false, 6,  '机酒门票、自驾游与度假消费'),
        (20203, '0,1,20203', 1, 'EXP_FITNESS',      '运动健身', '',        '健身,瑜伽,游泳,羽毛球,跑步,健身房,私教,运动装备',             '#10B981', '#ECFDF5', false, false, 7,  '健身卡、运动场馆、私教及运动装备'),
        (20203, '0,1,20203', 1, 'EXP_BEAUTY',       '美妆护肤', '',        '护肤,化妆品,美妆,理发,美甲,美容,SPA,防晒,面膜',               '#EC4899', '#FDF2F8', false, false, 8,  '护肤彩妆、理发美甲及个人护理'),
        (20203, '0,1,20203', 1, 'EXP_SUBSCRIPTION', '会员订阅', '固定账单', '会员,VIP,腾讯视频,爱奇艺,网易云,QQ音乐,iCloud,订阅',          '#6366F1', '#EEF2FF', false, true,  9,  '音视频会员、云存储与软件订阅'),
        (20203, '0,1,20203', 1, 'EXP_FAMILY',       '亲子母婴', '',        '母婴,奶粉,尿不湿,玩具,早教,托管,童装,孩子',                   '#F97316', '#FFF7ED', false, false, 10, '母婴用品、儿童教育与亲子支出'),
        (20203, '0,1,20203', 1, 'EXP_ELDER',        '孝敬长辈', '',        '父母,长辈,家用,孝敬,保健品,体检,长辈红包',                   '#DC2626', '#FEF2F2', false, false, 11, '赡养父母、长辈体检与家用支持'),

        -- ==================== 支出 -> 其他支出 (parent_id = 103) ====================
        (103, '0,1,103', 1, 'EXP_INSURANCE',    '商业保险', '固定账单', '保险,医疗险,重疾险,意外险,寿险,保费',                         '#4F46E5', '#EEF2FF', false, true,  4,  '商业医疗险、重疾险、意外险等保费'),
        (103, '0,1,103', 1, 'EXP_FINANCE_FEE',  '金融手续费', '',      '手续费,利息,年费,违约金,转账费,分期费,税费',                  '#64748B', '#F8FAFC', false, false, 5,  '银行手续费、分期利息、卡年费与税费'),
        (103, '0,1,103', 1, 'EXP_CHARITY',      '公益捐赠', '',        '捐款,公益,慈善,水滴筹,腾讯公益',                              '#E11D48', '#FFF1F2', false, false, 6,  '公益捐助与慈善支出'),
        (103, '0,1,103', 1, 'EXP_LOSS',         '坏账损失', '',        '丢钱,罚款,赔偿,坏账,报损',                                    '#475569', '#F1F5F9', false, false, 7,  '遗失、违约赔偿、罚款及坏账'),

        -- ==================== 收入 -> 常规收入 (parent_id = 201) ====================
        (201, '0,2,201', 2, 'INC_BONUS',        '奖金绩效', '激励收入', '奖金,年终奖,绩效,提成,全勤奖,项目奖,十三薪',                  '#059669', '#ECFDF5', false, false, 5,  '绩效奖金、销售提成与年终奖'),
        (201, '0,2,201', 2, 'INC_ALLOWANCE',    '补贴津贴', '',        '补贴,餐补,房补,交通补贴,公积金提取,生育津贴,政府补贴',        '#0D9488', '#F0FDFA', false, false, 6,  '餐补房补、公积金提取及政策补贴'),
        (201, '0,2,201', 2, 'INC_RENT',         '房租租金', '固定收入', '房租,租金,收租,车位出租',                                     '#0284C7', '#F0F9FF', false, true,  7,  '房屋、车位等不动产租金收入'),
        (201, '0,2,201', 2, 'INC_BUSINESS',     '经营生意', '',        '营业额,货款,生意,网店,自媒体,广告分成,稿费,版权费',           '#16A34A', '#F0FDF4', false, false, 8,  '个体经营、电商、自媒体与版权收入'),

        -- ==================== 收入 -> 其他收入 (parent_id = 202) ====================
        (202, '0,2,202', 2, 'INC_SECONDHAND',   '二手闲置', '',        '闲鱼,转转,二手,闲置,回血,转让,变现',                          '#0891B2', '#ECFEFF', false, false, 2,  '闲置物品出售与二手回血'),
        (202, '0,2,202', 2, 'INC_REBATE',       '返现优惠', '',        '返现,返利,返佣,返点,积分兑换,立减,满减,优惠券',               '#D97706', '#FFFBEB', false, false, 3,  '购物返现、信用卡返利与积分变现'),
        (202, '0,2,202', 2, 'INC_INSURANCE_CLAIM', '理赔赔付', '',     '理赔,赔付,保险赔款,医保报销,运费险,赔偿',                     '#2563EB', '#EFF6FF', false, false, 4,  '保险理赔、医保返还与运费险赔付'),
        (202, '0,2,202', 2, 'INC_WINDFALL',     '意外所得', '',        '中奖,彩票,抽奖,意外之财,退税,个税退税',                       '#E11D48', '#FFF1F2', false, false, 5,  '个税退税、抽奖中奖等偶发收入'),
        (202, '0,2,202', 2, 'INC_OTHER',        '其他收入', '',        '其他收入,杂项收入,零散收入',                                  '#54615C', '#F8FAFC', false, false, 6,  '未归类的其他零散收入')
)
INSERT INTO public.ledger_category (
    user_id,
    ledger_id,
    parent_id,
    ancestors,
    level,
    node_type,
    direction,
    category_code,
    category_name,
    badge_text,
    keywords,
    icon,
    icon_type,
    icon_color,
    icon_bg_color,
    monthly_budget,
    over_budget_alert,
    include_in_total,
    is_pinned,
    is_fixed,
    is_selectable,
    sort_order,
    is_system,
    status,
    remark,
    is_deleted
)
SELECT
    0,
    0,
    s.parent_id,
    s.ancestors,
    3,
    3,
    s.direction,
    s.category_code,
    s.category_name,
    s.badge_text,
    s.keywords,
    '',
    'svg',
    s.icon_color,
    s.icon_bg_color,
    NULL,
    false,
    true,
    s.is_pinned,
    s.is_fixed,
    true,
    s.sort_order,
    true,
    1,
    s.remark,
    false
FROM seed_categories s
WHERE NOT EXISTS (
    SELECT 1
    FROM public.ledger_category c
    WHERE c.user_id = 0
      AND c.ledger_id = 0
      AND c.is_deleted = false
      AND (c.category_code = s.category_code OR (c.parent_id = s.parent_id AND c.category_name = s.category_name))
);
