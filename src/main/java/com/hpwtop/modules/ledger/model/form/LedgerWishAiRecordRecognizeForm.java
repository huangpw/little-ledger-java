package com.hpwtop.modules.ledger.model.form;

import java.util.List;
import lombok.Data;

@Data
public class LedgerWishAiRecordRecognizeForm {
    /** 已有 AI 识物记录 ID（选填，传入时更新该条记录避免重复新增）。 */
    private Long id;
    /** 所属账本ID（0为全局）。 */
    private Long ledgerId;
    /** 待识别物品图片 URL 列表（多张图片综合解析为一份商品数据）。 */
    private List<String> imageUrls;
    /** 提示词编码（选填，默认 wish_item_recognize）。 */
    private String promptCode;
    /** 指定模型名称（选填，为空时按提示词或系统默认模型）。 */
    private String modelName;
}
