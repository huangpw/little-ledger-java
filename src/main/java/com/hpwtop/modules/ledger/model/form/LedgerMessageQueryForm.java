package com.hpwtop.modules.ledger.model.form;

import lombok.Data;

@Data
public class LedgerMessageQueryForm {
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
    /** 消息类型（字典码：msg_type）。 */
    private String msgType;
    /** 发送范围（1=指定用户，2=全员广播）。 */
    private Integer targetScope;
    /** 跳转方式（none/page/tab/webview）。 */
    private String jumpType;
    /** 发布状态（0=草稿，1=已发布，2=已撤回）。 */
    private Integer publishStatus;
    /** 关联业务主键ID（溯源用）。 */
    private Long bizId;
}
