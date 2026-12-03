package com.hpwtop.modules.ledger.model.vo;

public record LedgerRecordAiLogSummary(
    /** 符合查询条件的记录总数。 */
    long totalCount,
    /** 识别中的记录数量。 */
    long recognizingCount,
    /** 识别成功的记录数量。 */
    long successCount,
    /** 识别失败的记录数量。 */
    long failedCount,
    /** 已采纳的识别记录数量。 */
    long adoptedCount
) {
}
