package com.hpwtop.modules.ledger.model.entity;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.time.OffsetDateTime;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

@Data
@Ignore // PostgreSQL 脚本维护唯一索引、外键、部分索引和触发器。
@Table(value = "ledger_message_user", comment = "消息与用户阅读状态关联表")
public class LedgerMessageUserEntity {
    /** 主键 ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 所属账本ID（0表示全局/平台消息，>0对应 ledger_book.id）。 */
    private Long ledgerId;
    /** 消息ID。 */
    private Long messageId;
    /** 用户ID。 */
    private Long userId;
    /** 是否已读。 */
    private Boolean isRead;
    /** 已读时间。 */
    private OffsetDateTime readAt;
    /** 用户单侧逻辑删除标记。 */
    private Boolean isDeleted;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最后更新时间。 */
    private OffsetDateTime updatedAt;

    /** 消息标题（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String messageTitle;
    /** 消息类型（budget_remind/record_remind/achievement/weekly_report/system）。 */
    @Column(ignore = true)
    private String msgType;
    /** 发送范围（1=指定用户，2=全员广播）。 */
    @Column(ignore = true)
    private Integer targetScope;
    /** 发布状态（0=草稿，1=已发布，2=已撤回）。 */
    @Column(ignore = true)
    private Integer publishStatus;
}
