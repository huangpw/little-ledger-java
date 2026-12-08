package com.hpwtop.modules.ledger.model.form;

import java.util.List;

public record LedgerBadgeUserDeleteForm(
    List<Long> ids
) {
}
