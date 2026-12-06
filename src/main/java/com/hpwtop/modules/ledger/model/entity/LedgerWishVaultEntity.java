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
@Ignore // PostgreSQL 脚本维护外键、部分索引、约束和触发器。
@Table(value = "ledger_wish_vault", comment = "心愿清单-心愿金库资金记录表")
public class LedgerWishVaultEntity {
    /** 登录用户域：ADMIN或APP，与userId一起区分真实归属。 */
    private String userType;

    /** 主键ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 所属用户ID。 */
    private Long userId;
    /** 所属账本ID（0为全局）。 */
    private Long ledgerId;
    /** 关联心愿商品ID。 */
    private Long wishId;

    /** 流向（1=存入，2=转出）。 */
    private Integer direction;
    /** 本次存入/转出金额（正数）。 */
    private BigDecimal amount;
    /** 币种代码。 */
    private String currencyCode;

    /** 支出账户ID（关联 ledger_account.id）。 */
    private Long fromAccountId;
    /** 存入专户/接收账户ID（关联 ledger_account.id）。 */
    private Long toAccountId;

    /** 操作后心愿累计已存金额快照。 */
    private BigDecimal savedAmountAfter;

    /** 资金来源（manual/initial/auto_surplus/weekly_plan）。 */
    private String sourceType;
    /** 是否开启每周定存计划。 */
    private Boolean enableWeeklyPlan;

    /** 业务发生精确时间。 */
    private OffsetDateTime bizTime;
    /** 业务发生日期。 */
    private LocalDate bizDate;
    /** 心愿存入便签。 */
    private String note;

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

    /** 关联心愿名称（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String wishName;
    /** 关联心愿状态（1=想要，2=对比中，3=进行中，4=已存满，5=已圆梦，6=已取消）。 */
    @Column(ignore = true)
    private Integer wishStatus;
    /** 心愿封面图片 URL（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String wishCoverUrl;
    /** 转出账户名称（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String fromAccountName;
    /** 转出账户主题色（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String fromAccountThemeColor;
    /** 转入账户名称（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String toAccountName;
    /** 转入账户主题色（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String toAccountThemeColor;

    /** 所属账本简称（非持久化字段，按 ledgerId 回填）。 */
    @Column(ignore = true)
    private String ledgerShortName;
}
