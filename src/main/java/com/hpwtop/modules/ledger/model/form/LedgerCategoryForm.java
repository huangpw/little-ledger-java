package com.hpwtop.modules.ledger.model.form;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;

@Data
public class LedgerCategoryForm {
    /** 主键 ID，修改时必填。 */
    @Schema(description = "修改时必填")
    private Long id;
    /** 所属用户 ID（0 表示系统内置默认分类，仅后台管理员可指定）。 */
    @Schema(description = "所属用户 ID（0 表示系统内置默认分类，仅后台管理员可指定）")
    private Long userId;
    /** 所属账本 ID，0 表示全局通用。 */
    @Schema(description = "所属账本 ID，0 表示全局通用")
    private Long ledgerId;

    /** 父节点 ID，0 表示顶级目录。 */
    @Schema(description = "父节点 ID，0 表示顶级目录")
    private Long parentId;
    /** 节点类型：1=目录，2=大类，3=明细分类。 */
    @Schema(description = "节点类型：1=目录，2=大类，3=明细分类")
    private Integer nodeType;
    /** 收支方向：1=支出，2=收入。 */
    @Schema(description = "收支方向：1=支出，2=收入")
    private Integer direction;

    /** 分类业务编码（预设分类建议必填，用户自定义可为空）。 */
    @Schema(description = "分类业务编码（预设分类建议必填，用户自定义可为空）")
    private String categoryCode;
    /** 分类名称，新增时必填。 */
    @Schema(description = "分类名称，新增时必填")
    private String categoryName;
    /** 展示标签文字。 */
    private String badgeText;
    /** 用于自动匹配的关键字。 */
    private String keywords;

    /** 图标标识（字体码点、图标名称或图片 URL）。 */
    private String icon;
    /** 图标类型（font=字体图标，svg=SVG 图标，url=图片链接）。 */
    private String iconType;
    /** 图标前景色。 */
    private String iconColor;
    /** 图标背景色。 */
    private String iconBgColor;

    /** 每月预算限额（仅支出分类生效，传 null 可清空）。 */
    @Schema(description = "每月预算限额（仅支出分类生效，传 null 可清空）")
    private BigDecimal monthlyBudget;
    /** 超出预算时是否提醒。 */
    private Boolean overBudgetAlert;
    /** 是否计入月度总收支。 */
    private Boolean includeInTotal;
    /** 是否置顶。 */
    private Boolean isPinned;
    /** 是否固定收支。 */
    private Boolean isFixed;
    /** 是否允许直接选择。 */
    private Boolean isSelectable;

    /** 排序序号（升序，值越小越靠前）。 */
    private Integer sortOrder;
    /** 是否系统预设，仅具有全部数据权限的后台管理员可设置。 */
    @Schema(description = "是否系统预设，仅具有全部数据权限的后台管理员可设置；修改时不传则保留原值")
    private Boolean isSystem;
    /** 状态：1=启用，0=停用。 */
    private Integer status;
    /** 备注信息。 */
    private String remark;

    /** 请求是否显式传入 monthlyBudget（区分未传值与传 null 清空）。 */
    @JsonIgnore
    @Setter(AccessLevel.NONE)
    private boolean monthlyBudgetProvided;

    @JsonSetter("monthlyBudget")
    public void setMonthlyBudget(BigDecimal monthlyBudget) {
        this.monthlyBudget = monthlyBudget;
        this.monthlyBudgetProvided = true;
    }
}
