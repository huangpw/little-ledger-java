package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerRecordEntity;
import com.hpwtop.modules.ledger.model.form.LedgerRecordForm;
import com.hpwtop.modules.ledger.model.form.LedgerRecordQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerRecordSummary;
import java.util.List;

public interface LedgerRecordService {
    Long add(Long operatorId, LedgerRecordForm form);

    void update(Long operatorId, LedgerRecordForm form);

    void delete(Long operatorId, List<Long> ids);

    LedgerRecordEntity info(Long operatorId, Long id);

    List<LedgerRecordEntity> list(Long operatorId, LedgerRecordQueryForm form);

    PageResult<LedgerRecordEntity> page(Long operatorId, LedgerRecordQueryForm form);

    LedgerRecordSummary summary(Long operatorId, LedgerRecordQueryForm form);
}
