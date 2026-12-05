-- 新增内置 AI 提示词：商品链接一键识别解析（wish_link_parse）
SELECT setval(
    pg_get_serial_sequence('public.ledger_ai_prompt', 'id'),
    COALESCE((SELECT MAX(id) FROM public.ledger_ai_prompt), 1),
    true
);

INSERT INTO public.ledger_ai_prompt (
    prompt_code,
    prompt_name,
    model_name,
    system_prompt,
    user_prompt,
    temperature,
    status,
    remark,
    is_deleted
)
SELECT
    'wish_link_parse',
    '心愿商品链接智能解析',
    '',
    '你是专业的心愿清单商品信息提炼助手。请根据用户提供的商品分享文案、链接与抓取到的网页元数据，提炼结构化商品信息，并仅返回合法 JSON 对象（不要包含 Markdown 代码块或多余解释），字段如下：wishName（精简后的心愿名称，去掉【官方正品】【顺丰包邮】【百亿补贴】等营销词，保留核心品牌+品名+型号，不超过64字）、productTitle（较完整的商品标题，不超过200字）、targetAmount（数字，仅当输入文本或元数据中明确出现价格时填写，严禁猜测或编造，没有则返回null）、originalPrice（数字，原价/划线价，没有则返回null）、currencyCode（币种如CNY/USD/HKD/JPY，默认CNY）、categoryCode（从给定可选心愿分类编码中选择最匹配的一个）、shopName（店铺名称，没有返回空字符串）、specDesc（规格/颜色/容量等SKU描述，没有返回空字符串）、declaration（简短的心愿描述或种草理由，不超过40字，没有可返回空字符串）。',
    '请解析以下商品信息：
平台：{{platform}}
链接：{{url}}
原始分享文案：{{rawText}}
网页标题：{{pageTitle}}
网页描述：{{pageDesc}}
抓取到的价格线索：{{priceHint}}
抓取到的店铺线索：{{shopHint}}
可选心愿分类（编码=名称）：{{categories}}
请严格按 JSON 格式返回。',
    0.10,
    1,
    '内置提示词：心愿管理商品链接/分享口令一键解析与字段清洗',
    false
WHERE NOT EXISTS (
    SELECT 1
    FROM public.ledger_ai_prompt
    WHERE prompt_code = 'wish_link_parse'
      AND is_deleted = false
);
