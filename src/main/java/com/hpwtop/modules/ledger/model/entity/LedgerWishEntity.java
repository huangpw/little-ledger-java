package com.hpwtop.modules.ledger.model.entity;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

@Data
@Ignore // PostgreSQL 脚本维护部分索引、约束和触发器。
@Table(value = "ledger_wish", comment = "心愿清单-心愿商品管理表")
public class LedgerWishEntity {
    /** 登录用户域：ADMIN或APP，与userId一起区分真实归属。 */
    private String userType;

    /** 主键ID。 */
    @Id(keyType = KeyType.Auto)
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

    /** 逻辑删除标记（true 表示已删除）。 */
    private Boolean isDeleted;
    /** 创建操作人 ID。 */
    private Long createdBy;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最后更新操作人 ID。 */
    private Long updatedBy;
    /** 最后更新时间。 */
    private OffsetDateTime updatedAt;

    /** 所属账本简称（非持久化字段，按 ledgerId 回填）。 */
    @Column(ignore = true)
    private String ledgerShortName;
}
