package com.hpwtop.modules.ledger.model.form;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class LedgerIconForm {
    /** 主键 ID，修改时必填。 */
    @Schema(description = "修改时必填")
    private Long id;

    /** 适用场景：expense/income/account/common，默认 expense。 */
    @Schema(description = "适用场景：expense/income/account/common，默认 expense")
    private String scene;

    /** 筛选分组标签（如：工作、投资、餐饮、其他），默认 其他。 */
    @Schema(description = "筛选分组标签（如：工作、投资、餐饮、其他），默认 其他")
    private String groupName;

    /** 图标名称，新增时必填。 */
    @Schema(description = "图标名称，新增时必填")
    private String iconName;

    /** 图标标识（图标名/字体码点/URL），新增时必填。 */
    @Schema(description = "图标标识（图标名/字体码点/URL），新增时必填")
    private String iconCode;

    /** 图标类型：font/svg/url，默认 font。 */
    @Schema(description = "图标类型：font/svg/url，默认 font")
    private String iconType;

    /** 排序（升序），默认 0。 */
    @Schema(description = "排序（升序），默认 0")
    private Integer sortOrder;

    /** 状态：1=启用，0=停用，默认 1。 */
    @Schema(description = "状态：1=启用，0=停用，默认 1")
    private Integer status;
}
