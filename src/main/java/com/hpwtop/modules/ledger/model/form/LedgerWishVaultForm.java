package com.hpwtop.modules.ledger.model.form;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Data;

@Data
public class LedgerWishVaultForm {
    /** 主键ID。 */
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
}
