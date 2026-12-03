package com.hpwtop.modules.ledger.model.vo;

import java.math.BigDecimal;

public record LedgerRecordSummary(
    /** 计入总收支的支出金额合计。 */
    BigDecimal totalExpense,
    /** 计入总收支的收入金额合计。 */
    BigDecimal totalIncome,
    /** 净收支金额（收入合计减支出合计）。 */
    BigDecimal netAmount,
    /** 符合查询条件的流水笔数。 */
    long count
) {
}
