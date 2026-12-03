-- 图标语义配色更新（PostgreSQL，可重复执行）。
-- 覆盖所有现有账户类型、收支分类和消息，包括停用及逻辑删除的数据。
-- 优先按业务编码选择色系，未匹配时按名称/内容匹配，最后使用所属业务的默认色系。
-- 前景/背景均为 #RRGGBB；同色系浅背景，当前调色板对比度均 >= 4.5:1。
-- 本脚本在事务中只修改 icon_color、icon_bg_color；updated_at 由原有触发器维护。
BEGIN;

CREATE TEMP TABLE ledger_icon_palette (
    palette_key TEXT PRIMARY KEY,
    foreground VARCHAR(7) NOT NULL CHECK (foreground ~ '^#[0-9A-F]{6}$'),
    background VARCHAR(7) NOT NULL CHECK (background ~ '^#[0-9A-F]{6}$')
) ON COMMIT DROP;
INSERT INTO ledger_icon_palette VALUES
    ('green', '#15803D', '#F0FDF4'),
    ('emerald', '#047857', '#ECFDF5'),
    ('teal', '#0F766E', '#F0FDFA'),
    ('cyan', '#0E7490', '#ECFEFF'),
    ('sky', '#0369A1', '#F0F9FF'),
    ('blue', '#1D4ED8', '#EFF6FF'),
    ('indigo', '#4338CA', '#EEF2FF'),
    ('violet', '#6D28D9', '#F5F3FF'),
    ('purple', '#7E22CE', '#FAF5FF'),
    ('pink', '#BE185D', '#FDF2F8'),
    ('rose', '#BE123C', '#FFF1F2'),
    ('red', '#B91C1C', '#FEF2F2'),
    ('orange', '#C2410C', '#FFF7ED'),
    ('amber', '#B45309', '#FFFBEB'),
    ('gold', '#A16207', '#FEFCE8'),
    ('stone', '#57534E', '#FAFAF9'),
    ('slate', '#475569', '#F8FAFC'),
    ('graphite', '#334155', '#F1F5F9');

CREATE TEMP TABLE ledger_icon_color_rule (
    domain TEXT NOT NULL,
    code TEXT NOT NULL,
    palette_key TEXT NOT NULL REFERENCES ledger_icon_palette(palette_key),
    PRIMARY KEY (domain, code)
) ON COMMIT DROP;
INSERT INTO ledger_icon_color_rule VALUES
    ('account', 'mobile_pay', 'teal'),
    ('account', 'bank_saving', 'blue'),
    ('account', 'credit_account', 'rose'),
    ('account', 'invest_goal', 'indigo'),
    ('account', 'cash_other', 'amber'),
    ('account', 'wechat_pay', 'green'),
    ('account', 'alipay', 'blue'),
    ('account', 'debit_card', 'blue'),
    ('account', 'credit_card', 'rose'),
    ('account', 'credit_line', 'red'),
    ('account', 'wealth_management', 'indigo'),
    ('account', 'dream_fund', 'violet'),
    ('account', 'cash', 'amber'),
    ('account', 'other', 'slate'),
    ('account', 'unionpay', 'red'),
    ('account', 'passbook', 'teal'),
    ('account', 'lent', 'cyan'),
    ('account', 'borrowed', 'orange'),
    ('account', 'bill', 'stone'),
    ('account', 'gift_card', 'pink'),
    ('account', 'stock', 'rose'),
    ('account', 'fund', 'indigo'),
    ('account', 'securities', 'blue'),
    ('account', 'prepaid_card', 'purple'),
    ('account', 'e_cny', 'red'),
    ('account', 'douyin_pay', 'graphite'),
    ('account', 'jd_pay', 'rose'),
    ('account', 'apple_pay', 'graphite'),
    ('account', 'time_deposit', 'teal'),
    ('account', 'housing_fund', 'sky'),
    ('account', 'medical_insurance', 'emerald'),
    ('account', 'campus_bus_card', 'cyan'),
    ('account', 'foreign_currency', 'indigo'),
    ('account', 'huabei', 'blue'),
    ('account', 'jd_baitiao', 'rose'),
    ('account', 'wechat_fenfu', 'green'),
    ('account', 'consumer_loan', 'orange'),
    ('account', 'mortgage_loan', 'red'),
    ('account', 'gold_asset', 'gold'),
    ('account', 'bond_account', 'teal'),
    ('account', 'pension_account', 'violet'),
    ('account', 'crypto_asset', 'indigo'),
    ('account', 'reimbursement', 'cyan'),
    ('account', 'deposit_escrow', 'amber'),
    ('account', 'membership_balance', 'purple'),
    ('account', 'virtual_coupon', 'pink'),
    ('category', 'dir_expense', 'rose'),
    ('category', 'dir_income', 'emerald'),
    ('category', 'exp_daily', 'orange'),
    ('category', 'exp_entertainment', 'violet'),
    ('category', 'exp_other_grp', 'slate'),
    ('category', 'inc_regular', 'emerald'),
    ('category', 'inc_other_grp', 'teal'),
    ('category', 'exp_food', 'orange'),
    ('category', 'exp_shopping', 'pink'),
    ('category', 'exp_transport', 'cyan'),
    ('category', 'exp_housing', 'sky'),
    ('category', 'exp_clothing', 'pink'),
    ('category', 'exp_medical', 'emerald'),
    ('category', 'exp_study', 'blue'),
    ('category', 'inc_salary', 'emerald'),
    ('category', 'inc_parttime', 'blue'),
    ('category', 'inc_invest', 'gold'),
    ('category', 'inc_gift', 'red'),
    ('category', 'inc_refund', 'teal'),
    ('category', 'exp_shopping2', 'pink'),
    ('category', 'exp_lifestyle', 'purple'),
    ('category', 'exp_social', 'rose'),
    ('category', 'exp_digital', 'indigo'),
    ('category', 'exp_services', 'teal'),
    ('category', 'exp_pet', 'amber'),
    ('category', 'exp_communication', 'blue'),
    ('category', 'exp_other', 'slate'),
    ('category', 'exp_snack', 'amber'),
    ('category', 'exp_grocery', 'green'),
    ('category', 'exp_utility', 'sky'),
    ('category', 'exp_car', 'blue'),
    ('category', 'exp_household', 'stone'),
    ('category', 'exp_travel', 'cyan'),
    ('category', 'exp_fitness', 'green'),
    ('category', 'exp_beauty', 'pink'),
    ('category', 'exp_subscription', 'indigo'),
    ('category', 'exp_family', 'orange'),
    ('category', 'exp_elder', 'rose'),
    ('category', 'exp_insurance', 'indigo'),
    ('category', 'exp_finance_fee', 'slate'),
    ('category', 'exp_charity', 'rose'),
    ('category', 'exp_loss', 'graphite'),
    ('category', 'inc_bonus', 'gold'),
    ('category', 'inc_allowance', 'teal'),
    ('category', 'inc_rent', 'sky'),
    ('category', 'inc_business', 'green'),
    ('category', 'inc_secondhand', 'cyan'),
    ('category', 'inc_rebate', 'amber'),
    ('category', 'inc_insurance_claim', 'blue'),
    ('category', 'inc_windfall', 'rose'),
    ('category', 'inc_other', 'teal'),
    ('message', 'budget_remind', 'amber'),
    ('message', 'record_remind', 'teal'),
    ('message', 'achievement', 'gold'),
    ('message', 'weekly_report', 'blue'),
    ('message', 'system', 'slate');

CREATE OR REPLACE FUNCTION pg_temp.ledger_icon_color_key(domain_name TEXT, business_code TEXT, label_text TEXT)
RETURNS TEXT LANGUAGE plpgsql AS $function$
DECLARE
    matched_key TEXT;
    semantic_text TEXT := lower(concat_ws(' ', business_code, label_text));
BEGIN
    SELECT r.palette_key INTO matched_key
    FROM pg_temp.ledger_icon_color_rule r
    WHERE r.domain = domain_name AND r.code = lower(COALESCE(business_code, ''));
    IF matched_key IS NOT NULL THEN
        RETURN matched_key;
    END IF;
    RETURN CASE
        WHEN semantic_text ~ '(微信|wechat)' THEN 'green'
        WHEN semantic_text ~ '(支付宝|alipay|花呗|huabei)' THEN 'blue'
        WHEN semantic_text ~ '(京东|jd_|红包|礼金|gift|红利)' THEN 'rose'
        WHEN semantic_text ~ '(黄金|贵金属|gold|奖金|bonus|成就|achievement)' THEN 'gold'
        WHEN semantic_text ~ '(餐饮|美食|food|餐费|亲子|母婴|family)' THEN 'orange'
        WHEN semantic_text ~ '(零食|饮品|咖啡|snack|现金|cash|预算|budget)' THEN 'amber'
        WHEN semantic_text ~ '(生鲜|买菜|grocery|健身|运动|fitness)' THEN 'green'
        WHEN semantic_text ~ '(医疗|医保|medical|health|工资|薪酬|salary|收入|income)' THEN 'emerald'
        WHEN semantic_text ~ '(交通|出行|transport|旅游|travel|报销|reimburse|二手|secondhand)' THEN 'cyan'
        WHEN semantic_text ~ '(水电|燃气|utility|住房|房租|housing|rent)' THEN 'sky'
        WHEN semantic_text ~ '(数码|digital|订阅|subscription|证券|securities|基金|fund|投资|invest)' THEN 'indigo'
        WHEN semantic_text ~ '(娱乐|电影|游戏|entertainment|梦想|dream|心愿)' THEN 'violet'
        WHEN semantic_text ~ '(美容|美妆|beauty|服饰|clothing|购物|shopping)' THEN 'pink'
        WHEN semantic_text ~ '(信用|credit|贷款|loan|借入|borrowed)' THEN 'red'
        WHEN semantic_text ~ '(储蓄|saving|银行|bank|通讯|communication|学习|study|report|报告)' THEN 'blue'
        WHEN semantic_text ~ '(退款|refund|存款|deposit|补贴|allowance|记账|record)' THEN 'teal'
        WHEN semantic_text ~ '(损失|loss|抖音|douyin|apple)' THEN 'graphite'
        ELSE CASE domain_name WHEN 'account' THEN 'blue' WHEN 'category' THEN 'teal' ELSE 'slate' END
    END;
END;
$function$;

-- 统一锁顺序，避免更新期间同一条数据被交叉改色。
LOCK TABLE public.ledger_account_type, public.ledger_category, public.ledger_message IN SHARE ROW EXCLUSIVE MODE;

UPDATE public.ledger_account_type AS target
SET icon_color = p.foreground, icon_bg_color = p.background
FROM pg_temp.ledger_icon_palette AS p
WHERE p.palette_key = pg_temp.ledger_icon_color_key('account', target.type_code, target.type_name)
  AND (target.icon_color IS DISTINCT FROM p.foreground OR target.icon_bg_color IS DISTINCT FROM p.background);

UPDATE public.ledger_category AS target
SET icon_color = p.foreground, icon_bg_color = p.background
FROM pg_temp.ledger_icon_palette AS p
WHERE p.palette_key = pg_temp.ledger_icon_color_key('category', target.category_code, target.category_name)
  AND (target.icon_color IS DISTINCT FROM p.foreground OR target.icon_bg_color IS DISTINCT FROM p.background);

UPDATE public.ledger_message AS target
SET icon_color = p.foreground, icon_bg_color = p.background
FROM pg_temp.ledger_icon_palette AS p
WHERE p.palette_key = pg_temp.ledger_icon_color_key('message', target.msg_type, concat_ws(' ', target.title, target.content))
  AND (target.icon_color IS DISTINCT FROM p.foreground OR target.icon_bg_color IS DISTINCT FROM p.background);

DROP FUNCTION pg_temp.ledger_icon_color_key(TEXT, TEXT, TEXT);
COMMIT;
