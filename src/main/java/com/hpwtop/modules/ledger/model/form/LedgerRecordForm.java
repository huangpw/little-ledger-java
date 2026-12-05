package com.hpwtop.modules.ledger.model.form;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.Data;

@Data
public class LedgerRecordForm {
    /** 主键 ID，修改时必填。 */
    @Schema(description = "修改时必填")
    private Long id;

    /** 所属用户 ID（仅后台管理员新增时可指定，留空默认使用账户所属用户）。 */
    @Schema(description = "所属用户 ID（仅后台管理员新增时可指定，留空默认使用账户所属用户）")
    private Long userId;

    /** 所属账本 ID，未传时由服务端解析个人账本。 */
    @Schema(description = "所属账本 ID，未传时由服务端解析个人账本")
    private Long ledgerId;

    /** 收支方向：1=支出，2=收入，新增时必填。 */
    @Schema(description = "收支方向：1=支出，2=收入，新增时必填")
    private Integer direction;

    /** 记账金额（恒为正数，精确到分），新增时必填。 */
    @Schema(description = "记账金额（恒为正数，精确到分），新增时必填")
    private BigDecimal amount;

    /** 币种代码，默认跟随账户币种或 CNY。 */
    @Schema(description = "币种代码，默认跟随账户币种或 CNY")
    private String currencyCode;

    /** 收支分类明细 ID，新增时必填。 */
    @Schema(description = "收支分类明细 ID，新增时必填")
    private Long categoryId;

    /** 支付/收款账户 ID，新增时必填。 */
    @Schema(description = "支付/收款账户 ID，新增时必填")
    private Long accountId;

    /** 记账精确时间，默认当前时间。 */
    @Schema(description = "记账精确时间，默认当前时间")
    private OffsetDateTime recordTime;

    /** 记账日期，默认取 recordTime 对应日期。 */
    @Schema(description = "记账日期，默认取 recordTime 对应日期")
    private LocalDate recordDate;

    /** 是否计入月度总收支，留空时默认继承分类配置。 */
    @Schema(description = "是否计入月度总收支，留空时默认继承分类配置")
    private Boolean includeInTotal;

    /** 录入方式：manual/ai_ocr/shortcut/import/recurring，默认 manual。 */
    @Schema(description = "录入方式：manual/ai_ocr/shortcut/import/recurring，默认 manual")
    private String sourceType;

    /** 备注信息。 */
    @Schema(description = "备注信息")
    private String remark;

    /** 凭证图片/小票附件 URL 列表。 */
    @Schema(description = "凭证图片/小票附件 URL 列表")
    private List<String> attachmentUrls;
}
