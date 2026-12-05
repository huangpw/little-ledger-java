package com.hpwtop.modules.ledger.service.impl;

import cn.hutool.crypto.digest.DigestUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.hpwtop.core.ai.AiChatRequest;
import com.hpwtop.core.ai.AiChatResponse;
import com.hpwtop.core.ai.AiModelService;
import com.hpwtop.core.cache.HpwtopCache;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.file.strategy.CosFileUploadStrategy;
import com.hpwtop.modules.dict.entity.DictInfoEntity;
import com.hpwtop.modules.dict.entity.DictTypeEntity;
import com.hpwtop.modules.dict.mapper.DictInfoMapper;
import com.hpwtop.modules.dict.mapper.DictTypeMapper;
import com.hpwtop.modules.ledger.mapper.LedgerAiPromptMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerAiPromptEntity;
import com.hpwtop.modules.ledger.model.form.LedgerWishLinkParseForm;
import com.hpwtop.modules.ledger.model.vo.LedgerWishLinkParseResult;
import com.hpwtop.modules.ledger.service.LedgerWishLinkParseService;
import com.mybatisflex.core.query.QueryWrapper;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class LedgerWishLinkParseServiceImpl implements LedgerWishLinkParseService {
    private static final String PROMPT_CODE = "wish_link_parse";
    private static final String DICT_KEY_WISH_CATEGORY = "wish_category";
    private static final String DICT_KEY_WISH_TAG = "wish_tag";
    private static final String CACHE_PREFIX = "ledger:wish:linkParse:v2:";
    private static final long CACHE_TTL_SECONDS = 3600L;
    private static final int MAX_REDIRECTS = 5;
    private static final int MAX_HTML_BYTES = 1_500_000;
    private static final int MAX_IMAGE_BYTES = 5_000_000;
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    private static final String MOBILE_UA =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 "
            + "(KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1";
    private static final String DEFAULT_CATEGORIES =
        "digital_3c=数码3C, home_living=居家改善, life=品质生活, fashion=服饰鞋包, "
            + "beauty=美妆护肤, travel=户外旅行, study=知识资产, desk=桌面好物, other=其他心愿";
    private static final String DEFAULT_WISH_TAGS =
        "HOME_IMPROVEMENT=居家改善, DESK_ESSENTIALS=桌面好物, LEARNING=学习进修, DIGITAL_UPGRADE=数码升级, "
            + "PRODUCTIVITY=效率提升, LIFESTYLE=生活品质, FITNESS=运动健身, HOBBY=兴趣爱好, "
            + "OUTDOOR=户外出行, SELF_REWARD=自我奖励, COLLECTION=收藏爱好, GIFT=节日礼物";

    private static final Pattern URL_PATTERN = Pattern.compile("https?://[^\\s<>\"'\\u4e00-\\u9fa5]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern BRACKET_TITLE_PATTERN = Pattern.compile("[【「\\[《]([^】」\\]》]{2,80})[】」\\]》]");
    private static final Pattern PRICE_TEXT_PATTERN = Pattern.compile(
        "(?:¥|￥|RMB|到手价|券后价|现价|特价|价格|USD|\\$)[:：\\s]*([0-9]{1,9}(?:,[0-9]{3})*(?:\\.[0-9]{1,2})?)",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern TITLE_TAG_PATTERN = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern META_TAG_PATTERN = Pattern.compile("<meta\\s+[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTR_PATTERN = Pattern.compile("([a-zA-Z0-9_:-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')");
    private static final Pattern JSON_LD_PATTERN = Pattern.compile(
        "<script[^>]*type=[\"']application/ld\\+json[\"'][^>]*>(.*?)</script>",
        Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern CHARSET_PATTERN = Pattern.compile("charset=([a-zA-Z0-9_-]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern INLINE_PRICE_PATTERN = Pattern.compile(
        "\"(?:price|salePrice|currentPrice|promotionPrice|discountPrice|skuPrice|finalPrice|jdPrice|minGroupPrice)\"\\s*:\\s*\"?([0-9]{1,9}(?:\\.[0-9]{1,2})?)\"?",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern INLINE_ORIG_PRICE_PATTERN = Pattern.compile(
        "\"(?:originalPrice|marketPrice|linePrice|origPrice)\"\\s*:\\s*\"?([0-9]{1,9}(?:\\.[0-9]{1,2})?)\"?",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern INLINE_IMAGE_PATTERN = Pattern.compile(
        "\"(?:picUrl|pic|mainPic|imgUrl|imageUrl|hd_thumb_url|thumb_url|coverImage)\"\\s*:\\s*\"((?:https?:)?//[^\"\\s]{10,500}(?:\\.(?:jpg|jpeg|png|webp|avif)[^\"\\s]*)?)\"",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern CDN_IMAGE_PATTERN = Pattern.compile(
        "((?:https?:)?//[^\"'\\s<>]{5,300}(?:alicdn\\.com|360buyimg\\.com|pddpic\\.com|xhscdn\\.com|byteimg\\.com|poizon\\.com)/[^\"'\\s<>]{5,300}\\.(?:jpg|jpeg|png|webp))",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern INLINE_TITLE_PATTERN = Pattern.compile(
        "\"(?:itemTitle|goodsName|wareName|skuName|productTitle)\"\\s*:\\s*\"([^\"\\r\\n]{4,180})\"",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern INLINE_SHOP_PATTERN = Pattern.compile(
        "\"(?:shopName|sellerNick|venderName|mallName)\"\\s*:\\s*\"([^\"\\r\\n]{2,80})\"",
        Pattern.CASE_INSENSITIVE);

    private static final List<PlatformRule> PLATFORM_RULES = List.of(
        new PlatformRule("tmall", "天猫", List.of("tmall.")),
        new PlatformRule("taobao", "淘宝", List.of("taobao.", "tb.cn", "m.tb.cn")),
        new PlatformRule("jd", "京东", List.of("jd.com", "jd.hk", "3.cn", "u.jd.com")),
        new PlatformRule("pdd", "拼多多", List.of("pinduoduo.", "yangkeduo.")),
        new PlatformRule("douyin", "抖音", List.of("douyin.", "jinritemai.")),
        new PlatformRule("xhs", "小红书", List.of("xiaohongshu.", "xhslink.")),
        new PlatformRule("dewu", "得物", List.of("dewu.", "poizon.")),
        new PlatformRule("xianyu", "闲鱼", List.of("goofish.", "2.taobao.")),
        new PlatformRule("official", "官网", List.of("apple.com", "mi.com", "huawei.com", "sony.com", "dji.com", "nike.com"))
    );

    private static final Set<String> GARBAGE_TITLES = Set.of(
        "淘宝网", "淘宝网 - 淘！我喜欢", "手机淘宝", "天猫", "天猫tmall.com", "京东", "拼多多", "小红书", "抖音",
        "商品详情页", "宝贝详情", "商品详情", "商品不存在", "商品已下架", "页面不存在",
        "安全验证", "访问验证", "滑块验证", "登录", "请登录", "404", "403", "Just a moment...", "Access Denied"
    );

    private final LedgerAiPromptMapper aiPromptMapper;
    private final DictTypeMapper dictTypeMapper;
    private final DictInfoMapper dictInfoMapper;
    private final AiModelService aiModelService;
    private final CosFileUploadStrategy cosFileUploadStrategy;
    private final HpwtopCache hpwtopCache;

    private final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build();

    @Override
    public LedgerWishLinkParseResult parse(Long operatorId, LedgerWishLinkParseForm form) {
        if (operatorId == null || operatorId <= 0) {
            throw new HpwtopException("未登录", 401);
        }
        if (form == null || !StringUtils.hasText(form.getRawText())) {
            throw new HpwtopException("请先粘贴商品链接或分享口令", 400);
        }
        String rawText = form.getRawText().strip();
        if (rawText.length() > 2000) {
            rawText = rawText.substring(0, 2000);
        }

        boolean saveCoverToCos = !Boolean.FALSE.equals(form.getSaveCoverToCos());
        String cacheKey = CACHE_PREFIX + DigestUtil.md5Hex(rawText + "|" + saveCoverToCos);
        Object cached = hpwtopCache.get(cacheKey);
        if (cached instanceof LedgerWishLinkParseResult result) {
            return result;
        }

        String extractedUrl = extractUrl(rawText);
        String shareText = (StringUtils.hasText(extractedUrl) && !rawText.equals(extractedUrl))
            ? truncate(rawText, 500)
            : "";

        PlatformRule platform = detectPlatform(extractedUrl, rawText);
        PageMetadata meta = new PageMetadata();
        String resolvedUrl = extractedUrl;

        if (StringUtils.hasText(extractedUrl)) {
            FetchOutcome outcome = fetchPageSafely(extractedUrl);
            if (StringUtils.hasText(outcome.finalUrl)) {
                resolvedUrl = outcome.finalUrl;
                PlatformRule resolvedPlatform = detectPlatform(resolvedUrl, rawText);
                if (!"other".equals(resolvedPlatform.code)) {
                    platform = resolvedPlatform;
                }
            }
            if (StringUtils.hasText(outcome.html)) {
                meta = extractMetadata(outcome.html, resolvedUrl);
            }
        }

        String fallbackTitle = firstMeaningfulTitle(meta.title, extractBracketTitle(rawText));
        BigDecimal textPrice = extractPriceFromText(rawText);
        BigDecimal fetchedPrice = meta.price != null ? meta.price : textPrice;
        String fetchedCurrency = StringUtils.hasText(meta.currencyCode) ? meta.currencyCode : "CNY";

        // 实时加载字典库中的「心愿分类」和「心愿标签」选项供 AI 精准匹配
        Map<String, String> categoryDictMap = loadDictOptionsMap(DICT_KEY_WISH_CATEGORY, form.getCategoryOptions());
        Map<String, String> wishTagDictMap = loadDictOptionsMap(DICT_KEY_WISH_TAG, form.getWishTagOptions());

        // 调用 AI 做标题清洗、图片优选、价格参考、规格/店铺提炼及字典库分类与标签匹配
        AiParsedFields aiFields = refineWithAi(
            rawText, platform, resolvedUrl, meta, fetchedPrice, categoryDictMap, wishTagDictMap
        );

        String finalWishName = firstMeaningfulTitle(
            aiFields.wishName,
            cleanTitleHeuristically(fallbackTitle)
        );
        String finalProductTitle = firstMeaningfulTitle(
            aiFields.productTitle,
            meta.title,
            fallbackTitle
        );
        String finalShopName = firstNonBlank(aiFields.shopName, meta.shopName);
        String finalSpecDesc = firstNonBlank(aiFields.specDesc, "");
        String finalDeclaration = firstNonBlank(aiFields.declaration, "");
        String finalCategoryCode = matchValidDictValue(aiFields.categoryCode, categoryDictMap);
        String finalWishTag = matchValidDictValue(aiFields.wishTag, wishTagDictMap);
        Integer finalPriority = (aiFields.priority != null && aiFields.priority >= 1 && aiFields.priority <= 3)
            ? aiFields.priority
            : null;
        String finalCurrency = firstNonBlank(aiFields.currencyCode, fetchedCurrency, "CNY").toUpperCase(Locale.ROOT);

        // 优先取网页抓取/正则提取的价格；若缺失但已识别出明确商品名，则采纳 AI 解析/估算的参考价
        BigDecimal finalPrice = fetchedPrice;
        if (finalPrice == null && aiFields.targetAmount != null
            && (hasAnyPriceHint(rawText, meta) || StringUtils.hasText(finalWishName))) {
            finalPrice = aiFields.targetAmount;
        }
        BigDecimal finalOriginalPrice = meta.originalPrice != null
            ? meta.originalPrice
            : (aiFields.originalPrice != null && (hasAnyPriceHint(rawText, meta) || StringUtils.hasText(finalWishName))
                ? aiFields.originalPrice
                : null);

        // 封面图优先取页面主图或 AI 优选候选图，并转存至腾讯云 COS（防盗链 / 防失效）
        String rawCoverCandidate = firstNonBlank(meta.coverUrl, aiFields.coverUrl);
        String finalCoverUrl = normalizeImageUrl(rawCoverCandidate, resolvedUrl);
        if (saveCoverToCos && StringUtils.hasText(finalCoverUrl)) {
            finalCoverUrl = transferCoverToCosSafely(finalCoverUrl, finalWishName);
        }

        boolean hasPageData = StringUtils.hasText(meta.title) || StringUtils.hasText(meta.coverUrl) || meta.price != null;
        String parseMode = hasPageData
            ? (aiFields.usedAi ? "full" : "html_only")
            : (aiFields.usedAi ? "ai_text" : "text_only");
        String parseMessage = buildFriendlyMessage(
            platform.name, finalWishName, finalCoverUrl, finalPrice, finalCategoryCode, finalWishTag, hasPageData
        );

        LedgerWishLinkParseResult result = LedgerWishLinkParseResult.builder()
            .platformCode(platform.code)
            .platformName(platform.name)
            .productUrl(truncate(StringUtils.hasText(extractedUrl) ? extractedUrl : rawText, 500))
            .resolvedUrl(truncate(StringUtils.hasText(resolvedUrl) ? resolvedUrl : extractedUrl, 1000))
            .shareText(shareText)
            .wishName(truncate(finalWishName, 64))
            .productTitle(truncate(finalProductTitle, 200))
            .coverUrl(truncate(finalCoverUrl, 500))
            .targetAmount(finalPrice)
            .originalPrice(finalOriginalPrice)
            .currencyCode(truncate(finalCurrency, 8))
            .categoryCode(truncate(finalCategoryCode, 32))
            .wishTag(truncate(finalWishTag, 64))
            .priority(finalPriority)
            .shopName(truncate(finalShopName, 100))
            .specDesc(truncate(finalSpecDesc, 128))
            .declaration(truncate(finalDeclaration, 300))
            .sourceType("link_parse")
            .parseMode(parseMode)
            .parseMessage(parseMessage)
            .build();

        if (StringUtils.hasText(finalWishName) || StringUtils.hasText(finalCoverUrl) || finalPrice != null) {
            hpwtopCache.set(cacheKey, result, CACHE_TTL_SECONDS);
        }
        return result;
    }

    private FetchOutcome fetchPageSafely(String startUrl) {
        String currentUrl = startUrl;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            URI uri;
            try {
                uri = URI.create(currentUrl);
            } catch (Exception e) {
                return new FetchOutcome(currentUrl, "");
            }
            if (!isSafePublicUri(uri)) {
                log.warn("拦截不安全的商品解析 URL: {}", currentUrl);
                return new FetchOutcome(currentUrl, "");
            }
            try {
                HttpRequest req = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", MOBILE_UA)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                    .GET()
                    .build();
                HttpResponse<InputStream> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream());
                int status = resp.statusCode();
                if (status >= 300 && status < 400) {
                    Optional<String> location = resp.headers().firstValue("location");
                    closeQuietly(resp.body());
                    if (location.isEmpty() || !StringUtils.hasText(location.get())) {
                        return new FetchOutcome(currentUrl, "");
                    }
                    currentUrl = uri.resolve(location.get().strip()).toString();
                    continue;
                }
                if (status < 200 || status >= 300) {
                    closeQuietly(resp.body());
                    return new FetchOutcome(currentUrl, "");
                }
                byte[] bytes = readLimited(resp.body(), MAX_HTML_BYTES);
                String contentType = resp.headers().firstValue("content-type").orElse("");
                Charset charset = resolveCharset(contentType, bytes);
                return new FetchOutcome(currentUrl, new String(bytes, charset));
            } catch (Exception e) {
                log.info("抓取商品页面失败（将降级为文案+AI解析）: url={}, reason={}", currentUrl, e.getMessage());
                return new FetchOutcome(currentUrl, "");
            }
        }
        return new FetchOutcome(currentUrl, "");
    }

    private PageMetadata extractMetadata(String html, String baseUrl) {
        PageMetadata meta = new PageMetadata();
        if (!StringUtils.hasText(html)) {
            return meta;
        }

        // 1. 解析 JSON-LD Product 结构化数据（最准确）
        Matcher ldMatcher = JSON_LD_PATTERN.matcher(html);
        while (ldMatcher.find()) {
            String rawJson = ldMatcher.group(1);
            if (!StringUtils.hasText(rawJson)) {
                continue;
            }
            parseJsonLdNode(rawJson.strip(), meta);
        }

        // 2. 解析 OpenGraph / meta 标签
        Map<String, String> metaTags = new LinkedHashMap<>();
        Matcher metaMatcher = META_TAG_PATTERN.matcher(html);
        while (metaMatcher.find()) {
            String tag = metaMatcher.group();
            Map<String, String> attrs = parseAttributes(tag);
            String key = firstNonBlank(attrs.get("property"), attrs.get("name"), attrs.get("itemprop"));
            String content = attrs.get("content");
            if (StringUtils.hasText(key) && StringUtils.hasText(content)) {
                metaTags.putIfAbsent(key.toLowerCase(Locale.ROOT), unescapeHtml(content.strip()));
            }
        }

        if (!StringUtils.hasText(meta.title)) {
            meta.title = firstMeaningfulTitle(
                metaTags.get("og:title"),
                metaTags.get("twitter:title"),
                metaTags.get("title")
            );
        }
        if (!StringUtils.hasText(meta.description)) {
            meta.description = firstNonBlank(metaTags.get("og:description"), metaTags.get("description"));
        }
        if (!StringUtils.hasText(meta.coverUrl)) {
            meta.coverUrl = firstNonBlank(
                metaTags.get("og:image"),
                metaTags.get("twitter:image"),
                metaTags.get("image")
            );
        }
        if (meta.price == null) {
            meta.price = parsePositiveAmount(firstNonBlank(
                metaTags.get("product:price:amount"),
                metaTags.get("og:price:amount"),
                metaTags.get("price")
            ));
        }
        if (!StringUtils.hasText(meta.currencyCode)) {
            meta.currencyCode = firstNonBlank(
                metaTags.get("product:price:currency"),
                metaTags.get("og:price:currency")
            );
        }

        // 3. 兜底 <title>
        if (!StringUtils.hasText(meta.title)) {
            Matcher titleMatcher = TITLE_TAG_PATTERN.matcher(html);
            if (titleMatcher.find()) {
                String candidate = unescapeHtml(titleMatcher.group(1).replaceAll("\\s+", " ").strip());
                if (isMeaningfulTitle(candidate)) {
                    meta.title = candidate;
                }
            }
        }

        // 4. 兜底页面内联 JSON 价格、原价、标题、店铺及商品主图
        if (meta.price == null) {
            Matcher inlinePrice = INLINE_PRICE_PATTERN.matcher(html);
            if (inlinePrice.find()) {
                meta.price = parsePositiveAmount(inlinePrice.group(1));
            }
        }
        if (meta.originalPrice == null) {
            Matcher inlineOrig = INLINE_ORIG_PRICE_PATTERN.matcher(html);
            if (inlineOrig.find()) {
                meta.originalPrice = parsePositiveAmount(inlineOrig.group(1));
            }
        }
        if (!StringUtils.hasText(meta.title)) {
            Matcher inlineTitle = INLINE_TITLE_PATTERN.matcher(html);
            while (inlineTitle.find()) {
                String candidate = unescapeHtml(inlineTitle.group(1).strip());
                if (isMeaningfulTitle(candidate)) {
                    meta.title = candidate;
                    break;
                }
            }
        }
        if (!StringUtils.hasText(meta.shopName)) {
            Matcher inlineShop = INLINE_SHOP_PATTERN.matcher(html);
            if (inlineShop.find()) {
                meta.shopName = unescapeHtml(inlineShop.group(1).strip());
            }
        }

        if (StringUtils.hasText(meta.coverUrl)) {
            meta.coverUrl = normalizeImageUrl(meta.coverUrl, baseUrl);
            addCandidateImage(meta.candidateImages, meta.coverUrl);
        }
        Matcher inlineImg = INLINE_IMAGE_PATTERN.matcher(html);
        while (inlineImg.find() && meta.candidateImages.size() < 6) {
            addCandidateImage(meta.candidateImages, normalizeImageUrl(inlineImg.group(1), baseUrl));
        }
        Matcher cdnImg = CDN_IMAGE_PATTERN.matcher(html);
        while (cdnImg.find() && meta.candidateImages.size() < 6) {
            addCandidateImage(meta.candidateImages, normalizeImageUrl(cdnImg.group(1), baseUrl));
        }
        if (!StringUtils.hasText(meta.coverUrl) && !meta.candidateImages.isEmpty()) {
            meta.coverUrl = meta.candidateImages.get(0);
        }
        return meta;
    }

    private void addCandidateImage(List<String> list, String url) {
        if (!StringUtils.hasText(url) || list.contains(url)) {
            return;
        }
        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.contains("logo") || lower.contains("favicon") || lower.contains("avatar")
            || lower.contains("qrcode") || lower.contains("sprite") || lower.contains("icon")) {
            return;
        }
        list.add(url);
    }

    private void parseJsonLdNode(String rawJson, PageMetadata meta) {
        try {
            Object parsed = JSON.parse(rawJson);
            inspectJsonLdObject(parsed, meta);
        } catch (Exception ignored) {
        }
    }

    private void inspectJsonLdObject(Object node, PageMetadata meta) {
        if (node instanceof JSONArray arr) {
            for (Object item : arr) {
                inspectJsonLdObject(item, meta);
            }
            return;
        }
        if (!(node instanceof JSONObject obj)) {
            return;
        }
        Object graph = obj.get("@graph");
        if (graph != null) {
            inspectJsonLdObject(graph, meta);
        }
        String type = String.valueOf(obj.get("@type"));
        if (type != null && type.toLowerCase(Locale.ROOT).contains("product")) {
            String name = obj.getString("name");
            if (!StringUtils.hasText(meta.title) && isMeaningfulTitle(name)) {
                meta.title = unescapeHtml(name.strip());
            }
            if (!StringUtils.hasText(meta.description) && StringUtils.hasText(obj.getString("description"))) {
                meta.description = unescapeHtml(obj.getString("description").strip());
            }
            if (!StringUtils.hasText(meta.coverUrl)) {
                meta.coverUrl = extractImageFromJson(obj.get("image"));
            }
            Object offers = obj.get("offers");
            extractOffers(offers, meta);
            Object brand = obj.get("brand");
            if (!StringUtils.hasText(meta.shopName) && brand instanceof JSONObject brandObj) {
                meta.shopName = firstNonBlank(brandObj.getString("name"), "");
            }
        }
    }

    private void extractOffers(Object offers, PageMetadata meta) {
        if (offers instanceof JSONArray arr && !arr.isEmpty()) {
            extractOffers(arr.get(0), meta);
            return;
        }
        if (!(offers instanceof JSONObject obj)) {
            return;
        }
        if (meta.price == null) {
            meta.price = parsePositiveAmount(firstNonBlank(
                obj.getString("price"),
                obj.getString("lowPrice")
            ));
        }
        if (meta.originalPrice == null) {
            meta.originalPrice = parsePositiveAmount(obj.getString("highPrice"));
        }
        if (!StringUtils.hasText(meta.currencyCode) && StringUtils.hasText(obj.getString("priceCurrency"))) {
            meta.currencyCode = obj.getString("priceCurrency").strip().toUpperCase(Locale.ROOT);
        }
        Object seller = obj.get("seller");
        if (!StringUtils.hasText(meta.shopName) && seller instanceof JSONObject sellerObj) {
            meta.shopName = firstNonBlank(sellerObj.getString("name"), "");
        }
    }

    private String extractImageFromJson(Object imageObj) {
        if (imageObj instanceof String s && StringUtils.hasText(s)) {
            return s.strip();
        }
        if (imageObj instanceof JSONArray arr) {
            for (Object item : arr) {
                String found = extractImageFromJson(item);
                if (StringUtils.hasText(found)) {
                    return found;
                }
            }
        }
        if (imageObj instanceof JSONObject obj) {
            return firstNonBlank(obj.getString("url"), obj.getString("contentUrl"));
        }
        return "";
    }

    private Map<String, String> loadDictOptionsMap(String dictKey, List<String> fallbackHints) {
        Map<String, String> map = new LinkedHashMap<>();
        try {
            DictTypeEntity type = dictTypeMapper.selectOneByQuery(QueryWrapper.create()
                .eq(DictTypeEntity::getKey, dictKey));
            if (type != null && type.getId() != null) {
                List<DictInfoEntity> items = dictInfoMapper.selectListByQuery(QueryWrapper.create()
                    .eq(DictInfoEntity::getTypeId, type.getId())
                    .orderBy(DictInfoEntity::getOrderNum, true)
                    .orderBy(DictInfoEntity::getId, true));
                if (items != null) {
                    for (DictInfoEntity item : items) {
                        if (StringUtils.hasText(item.getValue()) && StringUtils.hasText(item.getName())) {
                            map.put(item.getValue().strip(), item.getName().strip());
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("加载字典 {} 失败，将使用前端传入/默认选项: {}", dictKey, e.getMessage());
        }
        if (map.isEmpty() && fallbackHints != null) {
            for (String hint : fallbackHints) {
                if (!StringUtils.hasText(hint)) continue;
                int eq = hint.indexOf('=');
                if (eq > 0 && eq < hint.length() - 1) {
                    map.put(hint.substring(0, eq).strip(), hint.substring(eq + 1).strip());
                }
            }
        }
        return map;
    }

    private String formatDictOptions(Map<String, String> map, String defaultText) {
        if (map == null || map.isEmpty()) {
            return defaultText;
        }
        List<String> entries = new ArrayList<>();
        map.forEach((k, v) -> entries.add(k + "=" + v));
        return String.join("、", entries);
    }

    private String matchValidDictValue(String raw, Map<String, String> dictMap) {
        if (!StringUtils.hasText(raw)) {
            return "";
        }
        String clean = raw.strip();
        if (dictMap == null || dictMap.isEmpty()) {
            return clean;
        }
        if (dictMap.containsKey(clean)) {
            return clean;
        }
        for (Map.Entry<String, String> entry : dictMap.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(clean) || entry.getValue().equalsIgnoreCase(clean)) {
                return entry.getKey();
            }
        }
        return "";
    }

    private AiParsedFields refineWithAi(
        String rawText,
        PlatformRule platform,
        String resolvedUrl,
        PageMetadata meta,
        BigDecimal fetchedPrice,
        Map<String, String> categoryDictMap,
        Map<String, String> wishTagDictMap
    ) {
        AiParsedFields out = new AiParsedFields();
        try {
            LedgerAiPromptEntity prompt = aiPromptMapper.selectOneByQuery(QueryWrapper.create()
                .eq(LedgerAiPromptEntity::getPromptCode, PROMPT_CODE)
                .eq(LedgerAiPromptEntity::getIsDeleted, false)
                .eq(LedgerAiPromptEntity::getStatus, 1));

            String systemPrompt = prompt != null && StringUtils.hasText(prompt.getSystemPrompt())
                ? prompt.getSystemPrompt()
                : "你是「拾账记」心愿清单的资深电商商品信息提炼专家。请结合分享口令、商品链接、网页元数据、候选商品图片和字典库中的「心愿分类」「心愿标签」选项，尽可能完整地提炼结构化商品信息，仅返回合法 JSON：wishName(精简心愿名<=64字，占位文案返回空)、productTitle(完整标题<=200字)、coverUrl(从候选图片优选主图URL)、targetAmount(当前到手价或明确商品的合理参考价，无则null)、originalPrice(原价，无则null)、currencyCode(默认CNY)、categoryCode(严格从可选心愿分类选编码)、wishTag(严格从可选心愿标签选编码)、priority(1高/2日常/3长远)、shopName(店铺名)、specDesc(规格)、declaration(<=80字简短心愿宣言)。";
            String userPromptTemplate = prompt != null && StringUtils.hasText(prompt.getUserPrompt())
                ? prompt.getUserPrompt()
                : "电商平台：{{platform}}\n商品链接：{{url}}\n原始分享文案：{{rawText}}\n网页标题：{{pageTitle}}\n网页描述：{{pageDesc}}\n抓取到的价格线索：{{priceHint}}\n抓取到的店铺线索：{{shopHint}}\n候选商品图片线索：{{imageHints}}\n可选心愿分类（编码=名称）：{{categories}}\n可选心愿标签（编码=名称）：{{wishTags}}";
            BigDecimal temperature = prompt != null && prompt.getTemperature() != null
                ? prompt.getTemperature()
                : new BigDecimal("0.15");
            String configuredModel = prompt != null && StringUtils.hasText(prompt.getModelName())
                ? prompt.getModelName().strip()
                : null;

            String categoriesText = formatDictOptions(categoryDictMap, DEFAULT_CATEGORIES);
            String wishTagsText = formatDictOptions(wishTagDictMap, DEFAULT_WISH_TAGS);
            String imageHintsText = meta.candidateImages.isEmpty()
                ? ""
                : String.join("\n", meta.candidateImages);

            String userPrompt = userPromptTemplate
                .replace("{{platform}}", platform.name + "(" + platform.code + ")")
                .replace("{{url}}", StringUtils.hasText(resolvedUrl) ? resolvedUrl : "")
                .replace("{{rawText}}", rawText)
                .replace("{{pageTitle}}", StringUtils.hasText(meta.title) ? truncate(meta.title, 300) : "")
                .replace("{{pageDesc}}", StringUtils.hasText(meta.description) ? truncate(meta.description, 400) : "")
                .replace("{{priceHint}}", fetchedPrice != null ? fetchedPrice.toPlainString() : "")
                .replace("{{shopHint}}", StringUtils.hasText(meta.shopName) ? meta.shopName : "")
                .replace("{{imageHints}}", imageHintsText)
                .replace("{{categories}}", categoriesText)
                .replace("{{wishTags}}", wishTagsText);

            AiChatResponse response = aiModelService.chat(AiChatRequest.builder()
                .model(configuredModel)
                .systemPrompt(systemPrompt)
                .userPrompt(userPrompt)
                .temperature(temperature)
                .jsonObjectMode(true)
                .build());

            JSONObject parsed = parseJsonObject(response.getContent());
            if (parsed != null) {
                out.usedAi = true;
                out.wishName = safeStr(parsed.getString("wishName"));
                out.productTitle = safeStr(parsed.getString("productTitle"));
                out.coverUrl = safeStr(parsed.getString("coverUrl"));
                out.targetAmount = parsePositiveAmount(parsed.get("targetAmount"));
                out.originalPrice = parsePositiveAmount(parsed.get("originalPrice"));
                out.currencyCode = safeStr(parsed.getString("currencyCode"));
                out.categoryCode = safeStr(parsed.getString("categoryCode"));
                out.wishTag = safeStr(parsed.getString("wishTag"));
                out.priority = parsed.getInteger("priority");
                out.shopName = safeStr(parsed.getString("shopName"));
                out.specDesc = safeStr(parsed.getString("specDesc"));
                out.declaration = safeStr(parsed.getString("declaration"));
            }
        } catch (Exception e) {
            log.warn("商品链接 AI 清洗失败，已降级为规则解析: {}", e.getMessage());
        }
        return out;
    }

    private String transferCoverToCosSafely(String imageUrl, String wishName) {
        try {
            URI uri = URI.create(imageUrl);
            if (!isSafePublicUri(uri)) {
                return imageUrl;
            }
            HttpRequest req = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(6))
                .header("User-Agent", MOBILE_UA)
                .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                .GET()
                .build();
            HttpResponse<InputStream> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                closeQuietly(resp.body());
                return imageUrl;
            }
            String contentType = resp.headers().firstValue("content-type").orElse("image/jpeg");
            if (!contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
                closeQuietly(resp.body());
                return imageUrl;
            }
            byte[] bytes = readLimited(resp.body(), MAX_IMAGE_BYTES);
            if (bytes.length == 0) {
                return imageUrl;
            }
            String ext = guessImageExt(contentType, imageUrl);
            String fileName = (StringUtils.hasText(wishName) ? truncate(wishName.replaceAll("[\\\\/:*?\"<>|]", ""), 32) : "wish-cover") + ext;
            return cosFileUploadStrategy.uploadBytes(bytes, fileName, contentType.split(";")[0].trim(), "AI");
        } catch (Exception e) {
            log.info("商品封面图转存 COS 失败，保留原始图片链接: url={}, reason={}", imageUrl, e.getMessage());
            return imageUrl;
        }
    }

    private String buildFriendlyMessage(
        String platformName,
        String wishName,
        String coverUrl,
        BigDecimal price,
        String categoryCode,
        String wishTag,
        boolean hasPageData
    ) {
        List<String> extracted = new ArrayList<>();
        if (StringUtils.hasText(wishName)) {
            extracted.add("名称");
        }
        if (StringUtils.hasText(coverUrl)) {
            extracted.add("封面");
        }
        if (price != null) {
            extracted.add("价格");
        }
        if (StringUtils.hasText(categoryCode)) {
            extracted.add("分类");
        }
        if (StringUtils.hasText(wishTag)) {
            extracted.add("标签");
        }
        if (extracted.isEmpty()) {
            return "已识别平台：" + platformName + "（该平台商品页需登录访问，建议直接粘贴带商品标题的完整分享口令，或手动补充）";
        }
        String joined = String.join("、", extracted);
        if (hasPageData && price != null && StringUtils.hasText(coverUrl)) {
            return "已识别" + platformName + "商品，自动填充" + joined + "并同步至平台比价";
        }
        return "已识别" + platformName + "商品并提取" + joined + "，其余信息请按需补充";
    }

    private boolean isSafePublicUri(URI uri) {
        if (uri == null || !StringUtils.hasText(uri.getScheme()) || !StringUtils.hasText(uri.getHost())) {
            return false;
        }
        String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            return false;
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if ("localhost".equals(host) || host.endsWith(".local") || host.endsWith(".internal")) {
            return false;
        }
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            if (addresses.length == 0) {
                return false;
            }
            for (InetAddress addr : addresses) {
                if (addr.isAnyLocalAddress()
                    || addr.isLoopbackAddress()
                    || addr.isLinkLocalAddress()
                    || addr.isSiteLocalAddress()
                    || addr.isMulticastAddress()) {
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String extractUrl(String rawText) {
        Matcher m = URL_PATTERN.matcher(rawText);
        if (!m.find()) {
            return "";
        }
        String url = m.group().strip();
        while (url.endsWith(")") || url.endsWith("]") || url.endsWith(",") || url.endsWith(";") || url.endsWith(".")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }

    private PlatformRule detectPlatform(String url, String rawText) {
        String target = ((url == null ? "" : url) + " " + (rawText == null ? "" : rawText)).toLowerCase(Locale.ROOT);
        for (PlatformRule rule : PLATFORM_RULES) {
            for (String kw : rule.keywords) {
                if (target.contains(kw)) {
                    return rule;
                }
            }
        }
        if (target.contains("天猫")) return new PlatformRule("tmall", "天猫", List.of());
        if (target.contains("淘宝") || target.contains("淘口令")) return new PlatformRule("taobao", "淘宝", List.of());
        if (target.contains("京东")) return new PlatformRule("jd", "京东", List.of());
        if (target.contains("拼多多")) return new PlatformRule("pdd", "拼多多", List.of());
        if (target.contains("抖音")) return new PlatformRule("douyin", "抖音", List.of());
        if (target.contains("小红书")) return new PlatformRule("xhs", "小红书", List.of());
        if (target.contains("得物")) return new PlatformRule("dewu", "得物", List.of());
        if (target.contains("闲鱼")) return new PlatformRule("xianyu", "闲鱼", List.of());
        return new PlatformRule("other", "其他", List.of());
    }

    private String extractBracketTitle(String rawText) {
        Matcher m = BRACKET_TITLE_PATTERN.matcher(rawText);
        while (m.find()) {
            String candidate = m.group(1).strip();
            if (isMeaningfulTitle(candidate)) {
                return candidate;
            }
        }
        return "";
    }

    private BigDecimal extractPriceFromText(String text) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        Matcher m = PRICE_TEXT_PATTERN.matcher(text);
        if (m.find()) {
            return parsePositiveAmount(m.group(1));
        }
        return null;
    }

    private boolean hasAnyPriceHint(String rawText, PageMetadata meta) {
        String combined = (rawText == null ? "" : rawText) + " "
            + (meta.title == null ? "" : meta.title) + " "
            + (meta.description == null ? "" : meta.description);
        return PRICE_TEXT_PATTERN.matcher(combined).find()
            || Pattern.compile("[0-9]+(?:\\.[0-9]{1,2})?\\s*(?:元|块|rmb|cny|usd)", Pattern.CASE_INSENSITIVE)
                .matcher(combined).find();
    }

    private String cleanTitleHeuristically(String title) {
        if (!StringUtils.hasText(title)) {
            return "";
        }
        String cleaned = title
            .replaceAll("[-_–—|]\\s*(淘宝网|天猫Tmall|天猫|京东|拼多多|小红书|抖音).*$", "")
            .replaceAll("【[^】]{0,16}】", "")
            .replaceAll("\\s+", " ")
            .strip();
        return StringUtils.hasText(cleaned) ? cleaned : title.strip();
    }

    private boolean isMeaningfulTitle(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        String s = value.strip();
        if (s.length() < 2) {
            return false;
        }
        for (String bad : GARBAGE_TITLES) {
            if (s.equalsIgnoreCase(bad) || s.contains("安全验证") || s.contains("人机验证")) {
                return false;
            }
        }
        return true;
    }

    private String firstMeaningfulTitle(String... candidates) {
        for (String c : candidates) {
            if (isMeaningfulTitle(c)) {
                return c.strip();
            }
        }
        return "";
    }

    private Map<String, String> parseAttributes(String tag) {
        Map<String, String> map = new LinkedHashMap<>();
        Matcher m = ATTR_PATTERN.matcher(tag);
        while (m.find()) {
            String key = m.group(1).toLowerCase(Locale.ROOT);
            String val = m.group(2) != null ? m.group(2) : m.group(3);
            map.put(key, val);
        }
        return map;
    }

    private String normalizeImageUrl(String imgUrl, String baseUrl) {
        if (!StringUtils.hasText(imgUrl)) {
            return "";
        }
        String s = imgUrl.strip();
        if (s.startsWith("//")) {
            return "https:" + s;
        }
        if (s.startsWith("http://") || s.startsWith("https://")) {
            return s;
        }
        if (StringUtils.hasText(baseUrl)) {
            try {
                return URI.create(baseUrl).resolve(s).toString();
            } catch (Exception ignored) {
            }
        }
        return "";
    }

    private String guessImageExt(String contentType, String url) {
        String ct = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        if (ct.contains("png")) return ".png";
        if (ct.contains("webp")) return ".webp";
        if (ct.contains("gif")) return ".gif";
        if (ct.contains("svg")) return ".svg";
        String lowerUrl = url == null ? "" : url.toLowerCase(Locale.ROOT);
        if (lowerUrl.contains(".png")) return ".png";
        if (lowerUrl.contains(".webp")) return ".webp";
        return ".jpg";
    }

    private Charset resolveCharset(String contentType, byte[] bytes) {
        if (StringUtils.hasText(contentType)) {
            Matcher m = CHARSET_PATTERN.matcher(contentType);
            if (m.find()) {
                try {
                    return Charset.forName(m.group(1).trim());
                } catch (Exception ignored) {
                }
            }
        }
        String head = new String(bytes, 0, Math.min(bytes.length, 2048), StandardCharsets.ISO_8859_1);
        Matcher m = CHARSET_PATTERN.matcher(head);
        if (m.find()) {
            try {
                return Charset.forName(m.group(1).trim());
            } catch (Exception ignored) {
            }
        }
        return StandardCharsets.UTF_8;
    }

    private byte[] readLimited(InputStream in, int maxBytes) throws Exception {
        try (InputStream stream = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int total = 0;
            int n;
            while ((n = stream.read(buf)) != -1) {
                int toWrite = Math.min(n, maxBytes - total);
                if (toWrite > 0) {
                    out.write(buf, 0, toWrite);
                    total += toWrite;
                }
                if (total >= maxBytes) {
                    break;
                }
            }
            return out.toByteArray();
        }
    }

    private void closeQuietly(InputStream in) {
        if (in != null) {
            try {
                in.close();
            } catch (Exception ignored) {
            }
        }
    }

    private JSONObject parseJsonObject(String content) {
        if (!StringUtils.hasText(content)) {
            return null;
        }
        String text = content.strip();
        if (text.startsWith("```")) {
            int nl = text.indexOf('\n');
            if (nl > 0) {
                text = text.substring(nl + 1);
            }
            if (text.endsWith("```")) {
                text = text.substring(0, text.length() - 3);
            }
            text = text.strip();
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            text = text.substring(start, end + 1);
        }
        try {
            return JSON.parseObject(text);
        } catch (Exception e) {
            return null;
        }
    }

    private BigDecimal parsePositiveAmount(Object raw) {
        if (raw == null) {
            return null;
        }
        String s = String.valueOf(raw).strip().replaceAll("[¥￥$,\\s]", "");
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) {
            return null;
        }
        try {
            BigDecimal val = new BigDecimal(s);
            if (val.signum() <= 0 || val.compareTo(MAX_AMOUNT) > 0) {
                return null;
            }
            return val.setScale(2, RoundingMode.HALF_UP);
        } catch (Exception e) {
            return null;
        }
    }

    private String unescapeHtml(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        return value
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ");
    }

    private String safeStr(String value) {
        if (!StringUtils.hasText(value) || "null".equalsIgnoreCase(value.strip())) {
            return "";
        }
        return value.strip();
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (StringUtils.hasText(v) && !"null".equalsIgnoreCase(v.strip())) {
                return v.strip();
            }
        }
        return "";
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        return value.length() > maxLen ? value.substring(0, maxLen) : value;
    }

    private record PlatformRule(String code, String name, List<String> keywords) {}

    private record FetchOutcome(String finalUrl, String html) {}

    private static class PageMetadata {
        String title = "";
        String description = "";
        String coverUrl = "";
        List<String> candidateImages = new ArrayList<>();
        BigDecimal price;
        BigDecimal originalPrice;
        String currencyCode = "";
        String shopName = "";
    }

    private static class AiParsedFields {
        boolean usedAi;
        String wishName = "";
        String productTitle = "";
        String coverUrl = "";
        BigDecimal targetAmount;
        BigDecimal originalPrice;
        String currencyCode = "";
        String categoryCode = "";
        String wishTag = "";
        Integer priority;
        String shopName = "";
        String specDesc = "";
        String declaration = "";
    }
}
