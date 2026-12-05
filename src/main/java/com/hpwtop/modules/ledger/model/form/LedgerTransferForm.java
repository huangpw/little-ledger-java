package com.hpwtop.modules.ledger.model.form;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.Data;

@Data
public class LedgerTransferForm {
    /** 主键 ID，修改时必填。 */
    @Schema(description = "修改时必填")
    private Long id;

    /** 所属用户 ID（仅后台管理员新增时可指定，留空默认使用转出账户所属用户）。 */
    @Schema(description = "所属用户 ID（仅后台管理员新增时可指定，留空默认使用转出账户所属用户）")
    private Long userId;

    /** 所属账本 ID，未传时由服务端解析个人账本。 */
    @Schema(description = "所属账本 ID，未传时由服务端解析个人账本")
    private Long ledgerId;

    /** 转账类型：self_transfer/credit_repay/transfer_in/transfer_out/borrow_in/lend_out，默认 self_transfer。 */
    @Schema(description = "转账类型：self_transfer/credit_repay/transfer_in/transfer_out/borrow_in/lend_out，默认 self_transfer")
    private String transferType;

    /** 转出账户 ID（内部互转/信用卡还款/转出给他人/借出资金必填）。 */
    @Schema(description = "转出账户 ID（内部互转/信用卡还款/转出给他人/借出资金必填）")
    private Long fromAccountId;

    /** 转入账户 ID（内部互转/信用卡还款/他人转入/借入资金必填）。 */
    @Schema(description = "转入账户 ID（内部互转/信用卡还款/他人转入/借入资金必填）")
    private Long toAccountId;

    /** 转账金额（恒为正数，精确到分），新增时必填。 */
    @Schema(description = "转账金额（恒为正数，精确到分），新增时必填")
    private BigDecimal amount;

    /** 转账手续费（默认 0.00；>0 时转出方实际扣减 amount + feeAmount）。 */
    @Schema(description = "转账手续费（默认 0.00；>0 时转出方实际扣减 amount + feeAmount）")
    private BigDecimal feeAmount;

    /** 币种代码，默认跟随转出账户币种或 CNY。 */
    @Schema(description = "币种代码，默认跟随转出账户币种或 CNY")
    private String currencyCode;

    /** 转账精确时间，默认当前时间。 */
    @Schema(description = "转账精确时间，默认当前时间")
    private OffsetDateTime transferTime;

    /** 转账日期，默认取 transferTime 对应日期。 */
    @Schema(description = "转账日期，默认取 transferTime 对应日期")
    private LocalDate transferDate;

    /** 录入方式：manual/ai_ocr/shortcut/import，默认 manual。 */
    @Schema(description = "录入方式：manual/ai_ocr/shortcut/import，默认 manual")
    private String sourceType;

    /** 备忘备注。 */
    @Schema(description = "备忘备注")
    private String remark;

    /** 凭证图片附件 URL 列表。 */
    @Schema(description = "凭证图片附件 URL 列表")
    private List<String> attachmentUrls;
}
