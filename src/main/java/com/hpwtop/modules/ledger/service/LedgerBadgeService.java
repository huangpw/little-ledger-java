package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerBadgeEntity;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeForm;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeQueryForm;
import java.util.List;
import java.util.Map;

public interface LedgerBadgeService {
    Long add(Long operatorId, LedgerBadgeForm form);

    void update(Long operatorId, LedgerBadgeForm form);

    void delete(Long operatorId, List<Long> ids);

    LedgerBadgeEntity info(Long operatorId, Long id);

    List<LedgerBadgeEntity> list(Long operatorId, LedgerBadgeQueryForm form);

    PageResult<LedgerBadgeEntity> page(Long operatorId, LedgerBadgeQueryForm form);

    Map<String, Object> summary(Long operatorId);
}
