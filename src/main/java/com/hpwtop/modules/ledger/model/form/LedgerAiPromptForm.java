package com.hpwtop.modules.ledger.model.form;

import java.math.BigDecimal;
import lombok.Data;

@Data
public class LedgerAiPromptForm {
    /** 主键 ID。 */
    private Long id;
    /** 场景唯一编码（如 bill_ocr / wish_item_recognize）。 */
    private String promptCode;
    /** 提示词名称。 */
    private String promptName;
    /** 指定模型名称（空则走默认）。 */
    private String modelName;
    /** 系统提示词（System Prompt）。 */
    private String systemPrompt;
    /** 用户提示词模板（User Prompt）。 */
    private String userPrompt;
    /** 模型温度参数（0.00~2.00）。 */
    private BigDecimal temperature;
    /** 状态（1=启用，0=停用）。 */
    private Integer status;
    /** 备注说明。 */
    private String remark;
}
