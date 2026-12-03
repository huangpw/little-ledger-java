package com.hpwtop.modules.ledger.model.form;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;

@Data
public class LedgerRecordQueryForm {
    /** 所属用户 ID（仅后台管理员筛选生效）。 */
    @Schema(description = "所属用户 ID（仅后台管理员筛选生效）")
    private Long userId;

    /** 所属账本 ID。 */
    @Schema(description = "所属账本 ID")
    private Long ledgerId;

    /** 收支方向：1=支出，2=收入。 */
    @Schema(description = "收支方向：1=支出，2=收入")
    private Integer direction;

    /** 收支分类 ID。 */
    @Schema(description = "收支分类 ID")
    private Long categoryId;

    /** 收支分类大类 ID。 */
    @Schema(description = "收支分类大类 ID")
    private Long parentCategoryId;

    /** 支付/收款账户 ID。 */
    @Schema(description = "支付/收款账户 ID")
    private Long accountId;

    /** 是否计入月度总收支。 */
    @Schema(description = "是否计入月度总收支")
    private Boolean includeInTotal;

    /** 录入来源：manual/ai_ocr/shortcut/import/recurring。 */
    @Schema(description = "录入来源：manual/ai_ocr/shortcut/import/recurring")
    private String sourceType;

    /** 开始日期（含）。 */
    @Schema(description = "开始日期（含）")
    private LocalDate startDate;

    /** 结束日期（含）。 */
    @Schema(description = "结束日期（含）")
    private LocalDate endDate;

    /** 最小金额。 */
    @Schema(description = "最小金额")
    private BigDecimal minAmount;

    /** 最大金额。 */
    @Schema(description = "最大金额")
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
