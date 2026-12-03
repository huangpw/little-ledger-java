package com.hpwtop.modules.ledger.model.form;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class LedgerIconQueryForm {
    /** 适用场景：expense/income/account/common。 */
    @Schema(description = "适用场景：expense/income/account/common")
    private String scene;

    /** 筛选分组标签。 */
    @Schema(description = "筛选分组标签")
    private String groupName;

    /** 图标类型：font/svg/url。 */
    @Schema(description = "图标类型：font/svg/url")
    private String iconType;

    /** 状态：1=启用，0=停用。 */
    @Schema(description = "状态：1=启用，0=停用")
    private Integer status;

    /** 关键字（模糊匹配图标名称、图标标识、分组标签）。 */
    @Schema(description = "关键字（模糊匹配图标名称、图标标识、分组标签）")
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
