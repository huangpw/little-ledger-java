package com.hpwtop.modules.ledger.model.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

/**
 * 成就徽章定义与规则配置实体，映射 public.ledger_badge 表。
 */
@Data
@Ignore
@Table("ledger_badge")
public class LedgerBadgeEntity {
    /** 主键ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 徽章唯一编码（如 first_record、streak_100）。 */
    private String badgeCode;
    /** 徽章名称。 */
    private String badgeName;
    /** 徽章分类：record/streak/budget/asset/wish/family/ai。 */
    private String category;
    /** 徽章等级：1=铜牌 2=银牌 3=金牌 4=钻石。 */
    private Integer tier;
    /** 获取规则说明（前端展示）。 */
    private String description;
    /** 后端规则计算指标编码。 */
    private String ruleCode;
    /** 达成目标阈值。 */
    private BigDecimal targetValue;
    /** 阈值单位（笔/天/个月/个/元/次）。 */
    private String unit;
    /** 适用端范围：all=全平台 app=移动端 web=Web与桌面端。 */
    private String platformScope;
    /** 图标标识或图片URL。 */
    private String icon;
    /** 图标前景色（HEX）。 */
    private String iconColor;
    /** 图标背景色（HEX）。 */
    private String iconBgColor;
    /** 解锁后附带的权益或荣誉说明。 */
    private String rewardText;
    /** 排序号（越小越靠前）。 */
    private Integer sortOrder;
    /** 是否系统预设徽章。 */
    private Boolean isSystem;
    /** 启用状态：1=启用 0=禁用。 */
    private Integer status;
    /** 后台备注。 */
    private String remark;
    /** 是否逻辑删除。 */
    private Boolean isDeleted;
    /** 创建人ID。 */
    private Long createdBy;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 更新人ID。 */
    private Long updatedBy;
    /** 更新时间。 */
    private OffsetDateTime updatedAt;
}
