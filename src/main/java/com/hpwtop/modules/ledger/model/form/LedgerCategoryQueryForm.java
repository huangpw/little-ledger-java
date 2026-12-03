package com.hpwtop.modules.ledger.model.form;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class LedgerCategoryQueryForm {
    /** 所属用户 ID（0 表示系统默认分类，仅后台管理员筛选生效）。 */
    @Schema(description = "所属用户 ID（0 表示系统默认分类，仅后台管理员筛选生效）")
    private Long userId;

    /** 所属账本 ID（正数查询该账本及全局分类，0 仅查询全局分类）。 */
    @Schema(description = "所属账本 ID（正数查询该账本及全局分类，0 仅查询全局分类）")
    private Long ledgerId;

    /** 父节点 ID。 */
    @Schema(description = "父节点 ID")
    private Long parentId;

    /** 收支方向：1=支出，2=收入。 */
    @Schema(description = "收支方向：1=支出，2=收入")
    private Integer direction;

    /** 节点类型：1=目录，2=大类，3=明细分类。 */
    @Schema(description = "节点类型：1=目录，2=大类，3=明细分类")
    private Integer nodeType;

    /** 树层级。 */
    @Schema(description = "树层级")
    private Integer level;

    /** 是否允许直接选择。 */
    @Schema(description = "是否允许直接选择")
    private Boolean isSelectable;

    /** 是否置顶。 */
    @Schema(description = "是否置顶")
    private Boolean isPinned;

    /** 是否固定收支。 */
    @Schema(description = "是否固定收支")
    private Boolean isFixed;

    /** 是否计入月度总收支。 */
    @Schema(description = "是否计入月度总收支")
    private Boolean includeInTotal;

    /** 状态：1=启用，0=停用。 */
    @Schema(description = "状态：1=启用，0=停用")
    private Integer status;

    /** 关键字（模糊匹配名称、编码、标签、匹配关键字、备注）。 */
    @Schema(description = "关键字（模糊匹配名称、编码、标签、匹配关键字、备注）")
    private String keyWord;

    /** 页码。 */
    @Schema(description = "页码")
    private Integer page;

    /** 每页条数。 */
    @Schema(description = "每页条数")
    private Integer size;

    /** 排序字段。 */
    @Schema(description = "排序字段")
    private String order;

    /** 排序方向：asc / desc。 */
    @Schema(description = "排序方向：asc / desc")
    private String sort;
}
