package com.hpwtop.modules.ledger.model.form;

import lombok.Data;

@Data
public class LedgerWishQueryForm {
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
    /** 心愿所属分类编码。 */
    private String categoryCode;
    /** 心愿标签编码（字典 wish_tag）。 */
    private String wishTag;
    /** 优先级别（1=高优先级，2=日常心愿，3=长远梦想）。 */
    private Integer priority;
    /** 添加来源（manual/link_parse/ai_photo）。 */
    private String sourceType;
    /** 储蓄测算模式（monthly/target_date）。 */
    private String planMode;
    /** 心愿状态（1=想要，2=对比中，3=进行中，4=已存满，5=已圆梦，6=已取消）。 */
    private Integer status;
    /** 是否在首页看板置顶展示。 */
    private Boolean isPinnedHome;
    /** 是否设为优先心愿。 */
    private Boolean isPriority;
    /** 消费结余是否自动转入心愿金库。 */
    private Boolean autoTransferSurplus;
}
