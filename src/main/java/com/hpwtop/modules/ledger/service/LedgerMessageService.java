package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerMessageEntity;
import com.hpwtop.modules.ledger.model.form.LedgerMessageForm;
import com.hpwtop.modules.ledger.model.form.LedgerMessageQueryForm;
import java.util.List;

public interface LedgerMessageService {
    Long add(Long operatorId, LedgerMessageForm form);

    void update(Long operatorId, LedgerMessageForm form);

    void delete(Long operatorId, List<Long> ids);

    LedgerMessageEntity info(Long operatorId, Long id);

    List<LedgerMessageEntity> list(Long operatorId, LedgerMessageQueryForm form);

    PageResult<LedgerMessageEntity> page(Long operatorId, LedgerMessageQueryForm form);
}
