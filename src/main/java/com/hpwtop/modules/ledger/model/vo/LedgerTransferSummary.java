package com.hpwtop.modules.ledger.model.vo;

import java.math.BigDecimal;

public record LedgerTransferSummary(
    /** 转账金额合计。 */
    BigDecimal totalAmount,
    /** 转账手续费合计。 */
    BigDecimal totalFee,
    /** 符合查询条件的流水笔数。 */
    long count
) {
}
