package com.hpwtop.modules.ledger.model.vo;

import java.math.BigDecimal;

public record LedgerWishSummary(
    /** 符合查询条件的记录总数。 */
    long totalCount,
    /** 想要状态的心愿数量。 */
    long needCount,
    /** 对比中状态的心愿数量。 */
    long comparingCount,
    /** 进行中状态的心愿数量。 */
    long inProgressCount,
    /** 已存满状态的心愿数量。 */
    long fundedCount,
    /** 已圆梦状态的心愿数量。 */
    long achievedCount,
    /** 已取消状态的心愿数量。 */
    long cancelledCount,
    /** 心愿目标金额合计。 */
    BigDecimal totalTargetAmount,
    /** 心愿累计已存金额合计。 */
    BigDecimal totalSavedAmount
) {
}
