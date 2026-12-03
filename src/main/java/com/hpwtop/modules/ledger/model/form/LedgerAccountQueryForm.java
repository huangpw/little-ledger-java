package com.hpwtop.modules.ledger.model.form;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class LedgerAccountQueryForm {
    /** 所属用户 ID（仅后台管理员按用户筛选生效）。 */
    @Schema(description = "所属用户 ID（仅后台管理员按用户筛选生效）")
    private Long userId;
    /** 正数查询该账本及共享账户，0 仅查询共享账户。 */
    @Schema(description = "正数查询该账本及共享账户，0 仅查询共享账户")
    private Long ledgerId;
    /** 账户一级大类ID（冗余字段，优化分组查询）。 */
    private Long parentTypeId;
    /** 账户类型明细ID（关联 ledger_account_type.id）。 */
    private Long accountTypeId;
    /** 状态（1=启用，0=停用/归档）。 */
    private Integer status;
    /** 是否计入净资产总额。 */
    private Boolean includeInNetWorth;
    /** 是否为默认记账账户。 */
    private Boolean isDefault;
    /** 模糊匹配账户名称、所属机构和副标题。 */
    @Schema(description = "模糊匹配账户名称、所属机构和副标题")
    private String keyWord;
    /** 页码，从 1 开始。 */
    private Integer page;
    /** 每页条数。 */
    private Integer size;
    /** 排序字段。 */
    @Schema(description = "排序字段")
    private String order;
    /** 排序方向：asc / desc。 */
    @Schema(description = "排序方向：asc / desc")
    private String sort;
}
