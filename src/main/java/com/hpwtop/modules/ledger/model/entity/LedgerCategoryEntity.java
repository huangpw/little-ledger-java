package com.hpwtop.modules.ledger.model.entity;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

@Data
@Ignore // PostgreSQL 脚本维护部分索引、约束和触发器。
@Table(value = "ledger_category", comment = "收支分类管理表")
public class LedgerCategoryEntity {
    /** 登录用户域：ADMIN或APP，与userId一起区分真实归属。 */
    private String userType;

    /** 主键 ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 所属用户 ID（0 表示系统默认分类）。 */
    private Long userId;
    /** 所属账本 ID（0 表示全局通用分类）。 */
    private Long ledgerId;

    /** 父节点 ID（0 表示顶级目录）。 */
    private Long parentId;
    /** 祖先节点 ID 路径，使用英文逗号分隔。 */
    private String ancestors;
    /** 树节点层级。 */
    private Integer level;
    /** 节点类型：1=目录，2=大类，3=明细分类。 */
    private Integer nodeType;
    /** 收支方向：1=支出，2=收入。 */
    private Integer direction;

    /** 分类业务编码（预设分类建议必填，用户自定义可为空）。 */
    private String categoryCode;
    /** 分类名称。 */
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

    /** 月度预算限额（仅支出分类生效，null 表示未设置）。 */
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
    /** 是否为系统内置数据。 */
    private Boolean isSystem;
    /** 关联的系统预设收支分类原数据 ID（复制自系统预设时写入原记录 ID，系统预设自身或自建为 null）。 */
    private Long systemPresetId;
    /** 状态：1=启用，0=停用。 */
    private Integer status;
    /** 备注信息。 */
    private String remark;
    /** 逻辑删除标记（true 表示已删除）。 */
    private Boolean isDeleted;
    /** 创建操作人 ID。 */
    private Long createdBy;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最后更新操作人 ID。 */
    private Long updatedBy;
    /** 最后更新时间。 */
    private OffsetDateTime updatedAt;

    /** 所属用户名称（非持久化字段，按 userId 回填）。 */
    @Column(ignore = true)
    private String userName;

    /** 子节点列表（仅用于返回树形结构，不持久化）。 */
    @Column(ignore = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<LedgerCategoryEntity> children;

    /** 所属账本简称（非持久化字段，按 ledgerId 回填）。 */
    @Column(ignore = true)
    private String ledgerShortName;
}
