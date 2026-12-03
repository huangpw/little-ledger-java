package com.hpwtop.modules.ledger.model.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.time.OffsetDateTime;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

@Data
@Ignore // PostgreSQL 脚本维护部分索引、约束和触发器。
@Table(value = "ledger_icon", comment = "图标管理表")
public class LedgerIconEntity {
    /** 主键 ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 适用场景：expense/income/account/common。 */
    private String scene;
    /** 筛选分组标签。 */
    private String groupName;
    /** 图标名称，新增时必填。 */
    private String iconName;
    /** 图标标识（图标名/字体码点/URL），新增时必填。 */
    private String iconCode;
    /** 图标类型：font/svg/url。 */
    private String iconType;
    /** 排序（升序），默认 0。 */
    private Integer sortOrder;
    /** 状态：1=启用，0=停用。 */
    private Integer status;
    /** 逻辑删除标记（true 表示已删除）。 */
    private Boolean isDeleted;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最后更新时间。 */
    private OffsetDateTime updatedAt;
}
