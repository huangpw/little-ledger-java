package com.hpwtop.modules.ledger.model.form;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class LedgerAccountTypeQueryForm {
    /** 所属用户 ID（0 表示系统预设）。 */
    @Schema(description = "所属用户 ID")
    private Long userId;

    /** 所属账本 ID（0 表示系统预设模板）。 */
    @Schema(description = "所属账本 ID")
    private Long ledgerId;

    /** 父级 ID。 */
    @Schema(description = "父级 ID")
    private Long parentId;

    /** 状态：1=启用，0=停用。 */
    @Schema(description = "状态：1=启用，0=停用")
    private Integer status;

    /** 账户性质：1=资产类，2=负债类，3=其他。 */
    @Schema(description = "账户性质：1=资产类，2=负债类，3=其他")
    private Integer accountNature;

    /** 是否信用账户。 */
    @Schema(description = "是否信用账户")
    private Boolean isCredit;

    /** 是否允许直接选择。 */
    @Schema(description = "是否允许直接选择")
    private Boolean isSelectable;

    /** 树层级。 */
    @Schema(description = "树层级")
    private Integer level;

    /** 关键字（模糊匹配名称、编码、副标题、备注）。 */
    @Schema(description = "关键字（模糊匹配名称、编码、副标题、备注）")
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
