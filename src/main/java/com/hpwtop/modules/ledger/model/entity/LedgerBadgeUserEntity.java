package com.hpwtop.modules.ledger.model.entity;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

/**
 * 用户徽章进度与点亮记录实体，映射 public.ledger_badge_user 表。
 */
@Data
@Ignore
@Table("ledger_badge_user")
public class LedgerBadgeUserEntity {
    /** 主键ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 所属账本ID（0表示个人全账本汇总成就，>0对应 ledger_book.id）。 */
    private Long ledgerId;
    /** 用户ID（关联 base_sys_user.id）。 */
    private Long userId;
    /** 徽章ID（关联 ledger_badge.id）。 */
    private Long badgeId;
    /** 当前进度值。 */
    private BigDecimal currentValue;
    /** 目标阈值快照。 */
    private BigDecimal targetValue;
    /** 达成进度百分比（0-100）。 */
    private Integer progressPercent;
    /** 是否已点亮解锁。 */
    private Boolean isUnlocked;
    /** 点亮解锁时间。 */
    private OffsetDateTime unlockedAt;
    /** 是否当前佩戴展示。 */
    private Boolean isWorn;
    /** 发放方式：auto=系统规则自动发放 manual=人工发放。 */
    private String grantSource;
    /** 备注说明。 */
    private String remark;
    /** 是否逻辑删除。 */
    private Boolean isDeleted;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 更新时间。 */
    private OffsetDateTime updatedAt;

    /** 关联徽章编码（非表字段）。 */
    @Column(ignore = true)
    private String badgeCode;
    /** 关联徽章名称（非表字段）。 */
    @Column(ignore = true)
    private String badgeName;
    /** 关联徽章分类（非表字段）。 */
    @Column(ignore = true)
    private String badgeCategory;
    /** 关联徽章等级（非表字段）。 */
    @Column(ignore = true)
    private Integer badgeTier;
    /** 关联徽章单位（非表字段）。 */
    @Column(ignore = true)
    private String badgeUnit;
    /** 关联徽章描述（非表字段）。 */
    @Column(ignore = true)
    private String badgeDescription;
    /** 关联徽章图标（非表字段）。 */
    @Column(ignore = true)
    private String badgeIcon;
    /** 关联徽章图标色（非表字段）。 */
    @Column(ignore = true)
    private String badgeIconColor;
    /** 关联徽章背景色（非表字段）。 */
    @Column(ignore = true)
    private String badgeIconBgColor;
    /** 关联用户名/昵称（非表字段）。 */
    @Column(ignore = true)
    private String userName;
    /** 关联账本简称（非表字段）。 */
    @Column(ignore = true)
    private String ledgerShortName;
}
