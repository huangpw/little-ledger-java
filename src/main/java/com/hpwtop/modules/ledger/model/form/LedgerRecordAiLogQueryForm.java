package com.hpwtop.modules.ledger.model.form;

import lombok.Data;

@Data
public class LedgerRecordAiLogQueryForm {
    /** 页码，从 1 开始。 */
    private Integer page;
    /** 每页条数。 */
    private Integer size;
    /** 排序字段名称。 */
    private String order;
    /** 排序方向（asc=升序，desc=降序）。 */
    private String sort;
    /** 模糊查询关键字，匹配商家、识别分类、识别账户、备注和模型名称。 */
    private String keyWord;

    /** 所属用户ID。 */
    private Long userId;
    /** 所属账本ID。 */
    private Long ledgerId;
    /** 识别出的收支方向（1=支出，2=收入）。 */
    private Integer direction;
    /** 自动匹配到的分类ID。 */
    private Long matchedCategoryId;
    /** 自动匹配到的账户ID。 */
    private Long matchedAccountId;
    /** 识别状态（0=识别中，1=成功，2=失败）。 */
    private Integer recognizeStatus;
    /** 是否已保存为正式记账流水，由保存记账操作维护。 */
    private Boolean isAdopted;
    /** 保存记账后关联的正式流水 ID，由保存记账操作回填。 */
    private Long recordId;
}
