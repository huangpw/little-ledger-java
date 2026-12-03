package com.hpwtop.modules.ledger.model.form;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;

@Data
public class LedgerTransferQueryForm {
    /** 所属用户 ID（仅后台管理员筛选生效）。 */
    @Schema(description = "所属用户 ID（仅后台管理员筛选生效）")
    private Long userId;

    /** 所属账本 ID。 */
    @Schema(description = "所属账本 ID")
    private Long ledgerId;

    /** 转账类型：self_transfer/credit_repay/transfer_in/transfer_out/borrow_in/lend_out。 */
    @Schema(description = "转账类型：self_transfer/credit_repay/transfer_in/transfer_out/borrow_in/lend_out")
    private String transferType;

    /** 转出账户 ID。 */
    @Schema(description = "转出账户 ID")
    private Long fromAccountId;

    /** 转入账户 ID。 */
    @Schema(description = "转入账户 ID")
    private Long toAccountId;

    /** 关联账户 ID（匹配转出或转入任一方）。 */
    @Schema(description = "关联账户 ID（匹配转出或转入任一方）")
    private Long accountId;

    /** 录入来源：manual/ai_ocr/shortcut/import。 */
    @Schema(description = "录入来源：manual/ai_ocr/shortcut/import")
    private String sourceType;

    /** 开始日期（含）。 */
    @Schema(description = "开始日期（含）")
    private LocalDate startDate;

    /** 结束日期（含）。 */
    @Schema(description = "结束日期（含）")
    private LocalDate endDate;

    /** 最小转账金额。 */
    @Schema(description = "最小转账金额")
    private BigDecimal minAmount;

    /** 最大转账金额。 */
    @Schema(description = "最大转账金额")
    private BigDecimal maxAmount;

    /** 关键字（模糊匹配备注）。 */
    @Schema(description = "关键字（模糊匹配备注）")
    private String keyWord;

    /** 页码。 */
    @Schema(description = "页码")
    private Integer page;

    /** 每页条数。 */
    @Schema(description = "每页条数")
    private Integer size;

    /** 排序字段。 */
    @Schema(description = "排序字段")
    private String order;

    /** 排序方向：asc / desc。 */
    @Schema(description = "排序方向：asc / desc")
    private String sort;
}
