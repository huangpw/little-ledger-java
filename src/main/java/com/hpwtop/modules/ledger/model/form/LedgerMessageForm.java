package com.hpwtop.modules.ledger.model.form;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import lombok.Data;

@Data
public class LedgerMessageForm {
    /** 主键 ID。 */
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
    private LinkedHashMap<String, Object> jumpParams;
    /** 关联业务主键ID（溯源用）。 */
    private Long bizId;

    /** 发布状态（0=草稿，1=已发布，2=已撤回）。 */
    private Integer publishStatus;
    /** 发布时间。 */
    private OffsetDateTime publishTime;
}
