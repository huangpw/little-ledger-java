package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerTransferEntity;
import com.hpwtop.modules.ledger.model.form.LedgerTransferForm;
import com.hpwtop.modules.ledger.model.form.LedgerTransferQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerTransferSummary;
import java.util.List;

public interface LedgerTransferService {
    Long add(Long operatorId, LedgerTransferForm form);

    void update(Long operatorId, LedgerTransferForm form);

    void delete(Long operatorId, List<Long> ids);

    LedgerTransferEntity info(Long operatorId, Long id);

    List<LedgerTransferEntity> list(Long operatorId, LedgerTransferQueryForm form);

    PageResult<LedgerTransferEntity> page(Long operatorId, LedgerTransferQueryForm form);

    LedgerTransferSummary summary(Long operatorId, LedgerTransferQueryForm form);
}
