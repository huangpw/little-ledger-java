package com.hpwtop.modules.ledger.model.form;

import lombok.Data;

@Data
public class LedgerMessageUserQueryForm {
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

    /** 所属账本ID（0表示全局/平台消息，>0对应 ledger_book.id）。 */
    private Long ledgerId;
    /** 消息ID。 */
    private Long messageId;
    /** 用户ID。 */
    private Long userId;
    /** 是否已读。 */
    private Boolean isRead;
}
