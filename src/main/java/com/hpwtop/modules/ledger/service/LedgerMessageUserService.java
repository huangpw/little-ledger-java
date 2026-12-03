package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerMessageUserEntity;
import com.hpwtop.modules.ledger.model.form.LedgerMessageUserForm;
import com.hpwtop.modules.ledger.model.form.LedgerMessageUserQueryForm;
import java.util.List;

public interface LedgerMessageUserService {
    Long add(Long operatorId, LedgerMessageUserForm form);

    void update(Long operatorId, LedgerMessageUserForm form);

    void delete(Long operatorId, List<Long> ids);

    LedgerMessageUserEntity info(Long operatorId, Long id);

    List<LedgerMessageUserEntity> list(Long operatorId, LedgerMessageUserQueryForm form);

    PageResult<LedgerMessageUserEntity> page(Long operatorId, LedgerMessageUserQueryForm form);

    Long markRead(Long operatorId, LedgerMessageUserForm form);
}
