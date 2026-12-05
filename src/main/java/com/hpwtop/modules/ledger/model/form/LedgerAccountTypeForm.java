package com.hpwtop.modules.ledger.model.form;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class LedgerAccountTypeForm {
    /** 主键 ID，修改时必填。 */
    @Schema(description = "修改时必填")
    private Long id;
    /** 所属用户 ID（0 表示系统预设，管理端全权限可指定）。 */
    @Schema(description = "所属用户 ID（0 表示系统预设）")
    private Long userId;
    /** 所属账本 ID（0 表示系统预设模板，>0 对应 ledger_book.id）。 */
    @Schema(description = "所属账本 ID（0 表示系统预设模板）")
    private Long ledgerId;
    /** 父级 ID，0 表示顶级。 */
    @Schema(description = "父级 ID，0 表示顶级")
    private Long parentId;

    /** 类型编码，新增时必填。 */
    @Schema(description = "类型编码，新增时必填")
    private String typeCode;
    /** 类型名称，新增时必填。 */
    @Schema(description = "类型名称，新增时必填")
    private String typeName;
    /** 分组副标题或提示文案。 */
    private String subtitle;
    /** 图标标识（字体码点/图标名/URL）。 */
    private String icon;
    /** 图标类型（font/svg/url）。 */
    private String iconType;
    /** 图标默认前景色。 */
    private String iconColor;
    /** 图标默认底色。 */
    private String iconBgColor;

    /** 账户性质（1=资产类，2=负债类，3=其他）。 */
    private Integer accountNature;
    /** 是否信用账户（控制额度/账单日/还款日表单）。 */
    private Boolean isCredit;
    /** 是否展示/建议填写卡号末四位。 */
    private Boolean needCardNo;
    /** 默认是否计入净资产总额。 */
    private Boolean defaultIncludeNetWorth;
    /** 新增账户时是否允许直接选择。 */
    private Boolean isSelectable;

    /** 是否系统预设。 */
    @Schema(description = "是否系统预设")
    private Boolean isSystem;
    /** 是否系统置顶，同级内优先显示。 */
    @Schema(description = "是否系统置顶，新增默认 false")
    private Boolean isPinned;

    /** 同级展示顺序（升序）。 */
    private Integer sortOrder;
    /** 状态（1=启用，0=停用）。 */
    private Integer status;
    /** 备注说明。 */
    private String remark;
}
