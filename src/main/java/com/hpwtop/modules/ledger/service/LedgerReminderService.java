package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerReminderEntity;
import com.hpwtop.modules.ledger.model.form.LedgerReminderForm;
import com.hpwtop.modules.ledger.model.form.LedgerReminderQueryForm;
import java.util.List;

public interface LedgerReminderService {
    Long add(Long operatorId, LedgerReminderForm form);

    void update(Long operatorId, LedgerReminderForm form);

    void delete(Long operatorId, List<Long> ids);

    LedgerReminderEntity info(Long operatorId, Long id);

    List<LedgerReminderEntity> list(Long operatorId, LedgerReminderQueryForm form);

    PageResult<LedgerReminderEntity> page(Long operatorId, LedgerReminderQueryForm form);
}
