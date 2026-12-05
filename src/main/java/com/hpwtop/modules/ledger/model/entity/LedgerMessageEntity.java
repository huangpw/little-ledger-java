package com.hpwtop.modules.ledger.model.entity;

import com.hpwtop.core.mybatis.handler.Fastjson2TypeHandler;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

@Data
@Ignore // PostgreSQL 脚本维护部分索引、约束和触发器。
@Table(value = "ledger_message", comment = "消息管理表")
public class LedgerMessageEntity {
    /** 主键 ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 所属账本ID（0表示全局/平台消息，>0对应 ledger_book.id）。 */
    private Long ledgerId;

    /** 消息类型（字典码：msg_type）。 */
    private String msgType;
    /** 消息标题。 */
    private String title;
    /** 消息正文。 */
    private String content;

    /** 图标标识。 */
    private String icon;
    /** 图标前景色。 */
    private String iconColor;
    /** 图标底色。 */
    private String iconBgColor;

    /** 发送范围（1=指定用户，2=全员广播）。 */
    private Integer targetScope;

    /** 跳转方式（none/page/tab/webview）。 */
    private String jumpType;
    /** 跳转目标页面路径或URL。 */
    private String jumpUrl;

    /** 跳转附带参数（JSONB）。 */
    @Column(typeHandler = Fastjson2TypeHandler.class)
    private LinkedHashMap<String, Object> jumpParams;

    /** 关联业务主键ID（溯源用）。 */
    private Long bizId;

    /** 发布状态（0=草稿，1=已发布，2=已撤回）。 */
    private Integer publishStatus;
    /** 发布时间。 */
    private OffsetDateTime publishTime;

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
}
