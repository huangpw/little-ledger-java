package com.hpwtop.modules.ledger.model.form;

import java.util.List;

public record LedgerWishAiRecordDeleteForm(
    /** 待删除记录的主键 ID 列表。 */
    List<Long> ids
) {
}
