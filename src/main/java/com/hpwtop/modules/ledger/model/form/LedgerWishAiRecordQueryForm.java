package com.hpwtop.modules.ledger.model.form;

import lombok.Data;

@Data
public class LedgerWishAiRecordQueryForm {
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

    /** 所属用户ID。 */
    private Long userId;
    /** 所属账本ID。 */
    private Long ledgerId;
    /** 关联心愿状态（1=想要，2=对比中，3=进行中，4=已存满，5=已圆梦，6=已取消）。 */
    private Integer wishStatus;
    /** 识别出的心愿分类编码。 */
    private String recognizedCategory;
    /** 识别状态（0=识别中，1=成功，2=失败）。 */
    private Integer recognizeStatus;
    /** 是否已采纳添加到心愿清单。 */
    private Boolean isAdopted;
    /** 关联生成的心愿ID。 */
    private Long wishId;
}
