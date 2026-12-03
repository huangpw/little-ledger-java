package com.hpwtop.modules.ledger.model.vo;

public record LedgerWishAiRecordSummary(
    /** 符合查询条件的记录总数。 */
    long totalCount,
    /** 关联心愿为想要状态的识别记录数量。 */
    long needCount,
    /** 关联心愿为对比中状态的识别记录数量。 */
    long comparingCount,
    /** 关联心愿为进行中状态的识别记录数量。 */
    long inProgressCount,
    /** 关联心愿为已存满状态的识别记录数量。 */
    long fundedCount,
    /** 关联心愿为已圆梦状态的识别记录数量。 */
    long achievedCount,
    /** 关联心愿为已取消状态的识别记录数量。 */
    long cancelledCount,
    /** 已采纳的识别记录数量。 */
    long adoptedCount,
    /** 识别成功的记录数量。 */
    long successCount
) {
}
