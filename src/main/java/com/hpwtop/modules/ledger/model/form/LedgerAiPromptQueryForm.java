package com.hpwtop.modules.ledger.model.form;

import lombok.Data;

@Data
public class LedgerAiPromptQueryForm {
    /** 页码，从 1 开始。 */
    private Integer page;
    /** 每页条数。 */
    private Integer size;
    /** 排序字段名称。 */
    private String order;
    /** 排序方向（asc=升序，desc=降序）。 */
    private String sort;
    /** 模糊查询关键字。 */
    private String keyWord;

    /** 场景唯一编码（如 bill_ocr / wish_item_recognize）。 */
    private String promptCode;
    /** 指定模型名称（空则走默认）。 */
    private String modelName;
    /** 状态（1=启用，0=停用）。 */
    private Integer status;
}
