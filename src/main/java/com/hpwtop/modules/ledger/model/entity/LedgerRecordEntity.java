package com.hpwtop.modules.ledger.model.entity;

import com.hpwtop.core.mybatis.handler.Fastjson2TypeHandler;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

@Data
@Ignore // PostgreSQL 脚本维护部分索引、约束和触发器。
@Table(value = "ledger_record", comment = "记账管理-收支记账流水表")
public class LedgerRecordEntity {
    /** 登录用户域：ADMIN或APP，与userId一起区分真实归属。 */
    private String userType;

    /** 主键 ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 所属用户 ID。 */
    private Long userId;
    /** 所属账本 ID（未传时由服务端解析个人账本）。 */
    private Long ledgerId;

    /** 收支方向：1=支出，2=收入，新增时必填。 */
    private Integer direction;
    /** 记账金额（恒为正数，精确到分）。 */
    private BigDecimal amount;
    /** 币种代码，默认跟随账户币种或 CNY。 */
    private String currencyCode;

    /** 收支分类明细 ID。 */
    private Long categoryId;
    /** 收支分类大类 ID。 */
    private Long parentCategoryId;
    /** 支付或收款账户 ID。 */
    private Long accountId;

    /** 记账精确时间（带时区）。 */
    private OffsetDateTime recordTime;
    /** 记账日期（按日、月统计使用）。 */
    private LocalDate recordDate;

    /** 是否计入月度总收支。 */
    private Boolean includeInTotal;
    /** 录入方式：manual/ai_ocr/shortcut/import/recurring，默认 manual。 */
    private String sourceType;
    /** 记账后账户余额快照。 */
    private BigDecimal balanceAfter;

    /** 备注信息。 */
    private String remark;

    /** 凭证图片/小票附件 URL 列表。 */
    @Column(typeHandler = Fastjson2TypeHandler.class)
    private List<String> attachmentUrls;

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

    /** 收支分类名称。 */
    @Column(ignore = true)
    private String categoryName;
    /** 所属分类大类名称（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String parentCategoryName;
    /** 分类图标（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String categoryIcon;
    /** 分类图标类型（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String categoryIconType;
    /** 分类图标前景色（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String categoryIconColor;
    /** 分类图标背景色（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String categoryIconBgColor;

    /** 账户名称。 */
    @Column(ignore = true)
    private String accountName;
    /** 账户主题色（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String accountThemeColor;
    /** 账户实际展示图标（含类型默认图标回退，不持久化）。 */
    @Column(ignore = true)
    private String accountEffectiveIcon;

    /** 所属账本简称（非持久化字段，按 ledgerId 回填）。 */
    @Column(ignore = true)
    private String ledgerShortName;
}
