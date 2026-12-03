package com.hpwtop.modules.ledger.model.vo;

public record LedgerAiPromptSummary(
    /** 符合查询条件的记录总数。 */
    long totalCount,
    /** 启用的提示词数量。 */
    long enabledCount,
    /** 停用的提示词数量。 */
    long disabledCount
) {
}
