package com.hpwtop.modules.ledger.model.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.time.OffsetDateTime;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

/** 账本实体（包含个人账本与家庭账本）。 */
@Data
@Ignore // PostgreSQL 脚本维护部分索引与检查约束。
@Table(value = "ledger_book", comment = "账本表")
public class LedgerBookEntity {
    /** 主键 ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 账本名称。 */
    private String name;
    /** 账本中文简称（最多 16 字）。 */
    private String shortName;
    /** 创建者用户 ID，由 ownerType 标识登录域；家庭账本关联 base_sys_user.id。 */
    private Long ownerId;
    /** 账本默认币种代码（如 CNY）。 */
    private String currencyCode;
    /** 账本默认时区（如 Asia/Shanghai）。 */
    private String timezone;
    /** 账本状态（active=正常，archived=已归档，deleted=已删除）。 */
    private String status;
    /** 乐观锁版本号（并发更新递增）。 */
    private Long revision;
    /** 账本类型：personal 个人，family 家庭。 */
    private String bookType;
    /** 创建者登录域：ADMIN 系统用户、APP 移动端用户。 */
    private String ownerType;
    /** 是否系统预设账本（true=后台系统预设模板账本，false=普通用户账本）。 */
    private Boolean isSystem;
    /** 关联的系统预设账本原数据 ID（复制自系统预设时写入原记录 ID，系统预设自身或自建为 null）。 */
    private Long systemPresetId;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最后更新时间。 */
    private OffsetDateTime updatedAt;
}
