package com.hpwtop.modules.ledger.model.vo;

import java.math.BigDecimal;

public record LedgerWishVaultSummary(
    /** 符合查询条件的记录总数。 */
    long totalCount,
    /** 想要状态对应的金库记录数量。 */
    long needCount,
    /** 对比中状态对应的金库记录数量。 */
    long comparingCount,
    /** 进行中状态对应的金库记录数量。 */
    long inProgressCount,
    /** 已存满状态对应的金库记录数量。 */
    long fundedCount,
    /** 已圆梦状态对应的金库记录数量。 */
    long achievedCount,
    /** 已取消状态对应的金库记录数量。 */
    long cancelledCount,
    /** 心愿金库存入金额合计。 */
    BigDecimal totalDepositAmount,
    /** 心愿金库转出金额合计。 */
    BigDecimal totalWithdrawAmount
) {
}
