package com.hpwtop.modules.ledger.model.form;

import lombok.Data;

@Data
public class LedgerReminderQueryForm {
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
    /** 每日记账提醒总开关。 */
    private Boolean isEnabled;
    /** 重复模式（daily/workdays/weekends/custom）。 */
    private String repeatMode;
    /** 提示音编码（water_drop/spring_stone/forest_breeze/vibrate_only）。 */
    private String soundCode;
    /** 休假免打扰开关。 */
    private Boolean vacationEnabled;
}
