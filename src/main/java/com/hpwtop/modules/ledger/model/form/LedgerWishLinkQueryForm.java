package com.hpwtop.modules.ledger.model.form;

import lombok.Data;

@Data
public class LedgerWishLinkQueryForm {
    /** 所属账本ID，由服务端验证归属。 */
    private Long ledgerId;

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
    /** 关联心愿商品ID。 */
    private Long wishId;
    /** 电商平台编码。 */
    private String platformCode;
    /** 是否为主选购买渠道。 */
    private Boolean isPrimary;
    /** 状态（1=有效，0=已失效/下架）。 */
    private Integer status;
}
