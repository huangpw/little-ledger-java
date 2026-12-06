package com.hpwtop.modules.ledger.model.entity;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

@Data
@Ignore
@Table(value = "ledger_account", comment = "用户资金账户")
public class LedgerAccountEntity {
    /** 登录用户域：ADMIN或APP，与userId一起区分真实归属。 */
    private String userType;

    /** 主键ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 所属用户ID。 */
    private Long userId;
    /** 所属用户姓名（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String userName;
    /** 所属账本ID（0为全局账户）。 */
    private Long ledgerId;
    /** 所属账本简称（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String ledgerShortName;
    /** 账户类型明细ID（关联 ledger_account_type.id）。 */
    private Long accountTypeId;
    /** 账户一级大类ID（冗余字段，优化分组查询）。 */
    private Long parentTypeId;

    /** 账户名称。 */
    private String accountName;
    /** 所属机构或银行名称。 */
    private String institutionName;
    /** 副标题/账户说明。 */
    private String subtitle;
    /** 卡号或账号末四位。 */
    private String cardLastFour;
    /** 展示标签（如主薪资卡、常用）。 */
    private String badgeText;
    /** 余额下方辅助提示文案。 */
    private String statusHint;

    /** 币种代码（默认CNY）。 */
    private String currencyCode;
    /** 初始余额。 */
    private BigDecimal initialBalance;
    /** 当前余额（负债/已用额度可为负数）。 */
    private BigDecimal currentBalance;
    /** 日收益（理财/货币基金类可选）。 */
    private BigDecimal dailyProfit;
    /** 是否计入净资产总额。 */
    private Boolean includeInNetWorth;
    /** 信用总额度。 */
    private BigDecimal creditLimit;
    /** 每月账单日（1-31）。 */
    private Integer billDay;
    /** 每月还款日（1-31）。 */
    private Integer repayDay;

    /** 自定义图标（空则继承类型图标）。 */
    private String icon;
    /** 实际展示图标（账户自定义图标为空时使用类型图标，不持久化）。 */
    @Column(ignore = true)
    private String effectiveIcon;
    /** 账户类型名称（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String accountTypeName;
    /** 所属账户大类名称（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String parentTypeName;
    /** 所属账户类型是否为信用账户（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private Boolean isCreditType;
    /** 账户主题色（HEX）。 */
    private String themeColor;
    /** 是否为默认记账账户。 */
    private Boolean isDefault;
    /** 备注信息。 */
    private String remark;
    /** 排序（升序）。 */
    private Integer sortOrder;
    /** 状态（1=启用，0=停用/归档）。 */
    private Integer status;
    /** 逻辑删除标记。 */
    private Boolean isDeleted;
    /** 创建操作人 ID。 */
    private Long createdBy;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最后更新操作人 ID。 */
    private Long updatedBy;
    /** 最后更新时间。 */
    private OffsetDateTime updatedAt;
}
