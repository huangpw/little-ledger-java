package com.hpwtop.modules.ledger.model.form;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.Data;

@Data
public class LedgerWishForm {
    /** 主键ID。 */
    private Long id;
    /** 所属用户ID。 */
    private Long userId;
    /** 所属账本ID（0为全局）。 */
    private Long ledgerId;

    /** 心愿商品名称。 */
    private String wishName;
    /** 商品链接（智能识别用）。 */
    private String productUrl;
    /** 心愿封面图片URL。 */
    private String coverUrl;
    /** 添加来源（manual/link_parse/ai_photo）。 */
    private String sourceType;

    /** 心愿所属分类编码。 */
    private String categoryCode;
    /** 心愿标签编码（字典 wish_tag）。 */
    private String wishTag;
    /** 优先级别（1=高优先级，2=日常心愿，3=长远梦想）。 */
    private Integer priority;

    /** 币种代码。 */
    private String currencyCode;
    /** 目标总金额。 */
    private BigDecimal targetAmount;
    /** 初始启动资金。 */
    private BigDecimal initialAmount;
    /** 当前累计已存金额。 */
    private BigDecimal savedAmount;

    /** 储蓄测算模式（monthly/target_date）。 */
    private String planMode;
    /** 每月计划/推荐存入金额。 */
    private BigDecimal monthlySaveAmount;
    /** 目标达成日期。 */
    private LocalDate targetDate;

    /** 消费结余是否自动转入心愿金库。 */
    private Boolean autoTransferSurplus;
    /** 是否在首页看板置顶展示。 */
    private Boolean isPinnedHome;
    /** 是否设为优先心愿。 */
    private Boolean isPriority;
    /** 心愿达成宣言/备忘录。 */
    private String declaration;

    /** 心愿状态（1=想要，2=对比中，3=进行中，4=已存满，5=已圆梦，6=已取消）。 */
    private Integer status;
    /** 达标/圆梦时间。 */
    private OffsetDateTime achievedAt;
    /** 实际购买时间。 */
    private OffsetDateTime purchasedAt;
    /** 排序序号（升序）。 */
    private Integer sortOrder;
    /** 多平台商品链接与比价列表（多表同时保存时使用）。 */
    private List<LedgerWishLinkForm> links;
}
