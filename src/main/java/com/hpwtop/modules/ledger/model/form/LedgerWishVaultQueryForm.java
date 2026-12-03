package com.hpwtop.modules.ledger.model.form;

import java.time.LocalDate;
import lombok.Data;

@Data
public class LedgerWishVaultQueryForm {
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
    /** 所属账本ID（0为全局）。 */
    private Long ledgerId;
    /** 关联心愿商品ID。 */
    private Long wishId;
    /** 关联心愿状态（1=想要，2=对比中，3=进行中，4=已存满，5=已圆梦，6=已取消）。 */
    private Integer wishStatus;
    /** 流向（1=存入，2=转出）。 */
    private Integer direction;
    /** 资金来源（manual/initial/auto_surplus/weekly_plan）。 */
    private String sourceType;
    /** 支付或收款账户 ID。 */
    private Long accountId;
    /** 查询开始日期（包含当天）。 */
    private LocalDate startDate;
    /** 查询结束日期（包含当天）。 */
    private LocalDate endDate;
}
