package com.hpwtop.modules.ledger.model.form;

import java.util.List;
import lombok.Data;

@Data
public class LedgerRecordAiLogRecognizeForm {
    /** 已有草稿记录 ID（选填，传入时更新该条记录避免重复新增）。 */
    private Long id;
    /** 待识别的小票或账单图片 URL（单图模式）。 */
    private String imageUrl;
    /** 待识别的图片 URL 列表（多图模式，综合解析为一份账单数据）。 */
    private List<String> imageUrls;
    /** 所属账本 ID（未传时由服务端解析个人账本）。 */
    private Long ledgerId;
    /** 识图记账提示词编码，留空时使用 bill_ocr。 */
    private String promptCode;
}
