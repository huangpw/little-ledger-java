package com.hpwtop.modules.ledger.model.entity;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

@Data
@Ignore // PostgreSQL 脚本维护部分索引、约束和触发器。
@Table(value = "ledger_account_type", comment = "账户类型")
public class LedgerAccountTypeEntity {
    /** 登录用户域：ADMIN或APP，与userId一起区分真实归属。 */
    private String userType;

    /** 主键ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 所属用户ID（0表示系统预设，>0对应 base_sys_user.id）。 */
    private Long userId;
    /** 所属账本ID（0表示系统预设模板，>0对应 ledger_book.id）。 */
    private Long ledgerId;
    /** 父级ID（0为顶级大类）。 */
    private Long parentId;
    /** 祖级路径，逗号分隔（如 0,1）。 */
    private String ancestors;
    /** 树层级（1=大类，2=明细类型，3=细分模板）。 */
    private Integer level;

    /** 类型唯一业务编码。 */
    private String typeCode;
    /** 类型名称。 */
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

    /** 同级展示顺序（升序）。 */
    private Integer sortOrder;
    /** 是否系统内置预设。 */
    private Boolean isSystem;
    /** 关联的系统预设账户类型原数据 ID（复制自系统预设时写入原记录 ID，系统预设自身或自建为 null）。 */
    private Long systemPresetId;
    /** 是否系统置顶，同级内优先显示。 */
    private Boolean isPinned;
    /** 状态（1=启用，0=停用）。 */
    private Integer status;
    /** 备注说明。 */
    private String remark;
    /** 逻辑删除标记。 */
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

    /** 所属账本简称（非持久化字段，按 ledgerId 回填）。 */
    @Column(ignore = true)
    private String ledgerShortName;

    /** 子节点列表（仅用于返回树形结构，不持久化）。 */
    @Column(ignore = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<LedgerAccountTypeEntity> children;
}
