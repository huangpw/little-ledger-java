package com.hpwtop.modules.ledger.model.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LedgerWishLinkParseResult implements Serializable {
    /** 识别平台编码（taobao/tmall/jd/pdd/douyin/xhs/dewu/xianyu/official/other）。 */
    private String platformCode;
    /** 平台展示名称。 */
    private String platformName;
    /** 提取后的规范商品链接。 */
    private String productUrl;
    /** 跟随短链重定向后的落地页链接。 */
    private String resolvedUrl;
    /** 原始分享口令（若输入包含非链接文案）。 */
    private String shareText;
    /** 清洗后的精简心愿名称（<= 64 字符）。 */
    private String wishName;
    /** 平台完整商品标题（<= 200 字符）。 */
    private String productTitle;
    /** 商品封面图 URL（优先转存至腾讯云 COS）。 */
    private String coverUrl;
    /** 识别到的目标金额/当前到手价（未识别到则为 null）。 */
    private BigDecimal targetAmount;
    /** 识别到的原价/划线价（未识别到则为 null）。 */
    private BigDecimal originalPrice;
    /** 币种代码（默认 CNY）。 */
    private String currencyCode;
    /** 推荐心愿分类编码（字典 wish_category）。 */
    private String categoryCode;
    /** 推荐心愿标签编码（字典 wish_tag）。 */
    private String wishTag;
    /** 推荐优先级（1=高优先级，2=日常心愿，3=长远梦想）。 */
    private Integer priority;
    /** 店铺名称。 */
    private String shopName;
    /** 商品规格 / SKU 描述。 */
    private String specDesc;
    /** 推荐心愿宣言/摘要。 */
    private String declaration;
    /** 固定返回 link_parse。 */
    private String sourceType;
    /** 解析模式（full=网页+AI完整解析，html_only=网页元数据解析，text_only=仅从分享文案提炼）。 */
    private String parseMode;
    /** 友好的解析结果提示信息。 */
    private String parseMessage;
}
