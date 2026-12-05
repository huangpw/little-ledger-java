package com.hpwtop.modules.ledger.model.form;

import java.time.OffsetDateTime;
import lombok.Data;

@Data
public class LedgerMessageUserForm {
    /** 主键 ID。 */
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
}
