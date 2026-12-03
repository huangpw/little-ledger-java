package com.hpwtop.modules.ledger.model.form;

import lombok.Data;

@Data
public class LedgerRecordAiLogRecognizeForm {
    /** 待识别的小票或账单图片 URL。 */
    private String imageUrl;
    /** 所属账本 ID（0 表示默认账本）。 */
    private Long ledgerId;
    /** 识图记账提示词编码，留空时使用 bill_ocr。 */
    private String promptCode;
}
