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
@Table(value = "ledger_transfer", comment = "记账管理-账户互转记录表")
public class LedgerTransferEntity {
    /** 登录用户域：ADMIN或APP，与userId一起区分真实归属。 */
    private String userType;

    /** 主键 ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 所属用户 ID。 */
    private Long userId;
    /** 所属账本 ID（未传时由服务端解析个人账本）。 */
    private Long ledgerId;
    /** 转账类型：self_transfer=内部互转，credit_repay=信用卡还款，transfer_in=他人转入，transfer_out=转出给他人，borrow_in=借入资金，lend_out=借出资金。 */
    private String transferType;

    /** 转出账户 ID（内部互转/信用卡还款/转出给他人/借出资金必填）。 */
    private Long fromAccountId;
    /** 转入账户 ID（内部互转/信用卡还款/他人转入/借入资金必填）。 */
    private Long toAccountId;

    /** 转账金额（恒为正数，精确到分）。 */
    private BigDecimal amount;
    /** 转账手续费（默认 0.00；>0 时转出方实际扣减 amount + feeAmount）。 */
    private BigDecimal feeAmount;
    /** 转账币种代码。 */
    private String currencyCode;

    /** 转账后转出账户余额快照。 */
    private BigDecimal fromBalanceAfter;
    /** 转账后转入账户余额快照。 */
    private BigDecimal toBalanceAfter;

    /** 转账精确时间（带时区）。 */
    private OffsetDateTime transferTime;
    /** 转账日期（按日统计使用）。 */
    private LocalDate transferDate;
    /** 录入方式：manual/ai_ocr/shortcut/import，默认 manual。 */
    private String sourceType;
    /** 备忘备注。 */
    private String remark;

    /** 凭证图片附件 URL 列表。 */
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
