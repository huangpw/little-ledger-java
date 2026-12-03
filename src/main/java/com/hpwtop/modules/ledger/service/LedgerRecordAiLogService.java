package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerRecordAiLogEntity;
import com.hpwtop.modules.ledger.model.form.LedgerRecordAiLogForm;
import com.hpwtop.modules.ledger.model.form.LedgerRecordAiLogQueryForm;
import com.hpwtop.modules.ledger.model.form.LedgerRecordAiLogRecognizeForm;
import com.hpwtop.modules.ledger.model.vo.LedgerRecordAiLogSummary;
import java.util.List;

public interface LedgerRecordAiLogService {
    Long add(Long operatorId, LedgerRecordAiLogForm form);

    void update(Long operatorId, LedgerRecordAiLogForm form);

    LedgerRecordAiLogEntity recognize(Long operatorId, LedgerRecordAiLogRecognizeForm form);

    Long adopt(Long operatorId, Long id);

    void delete(Long operatorId, List<Long> ids);

    LedgerRecordAiLogEntity info(Long operatorId, Long id);

    List<LedgerRecordAiLogEntity> list(Long operatorId, LedgerRecordAiLogQueryForm form);

    PageResult<LedgerRecordAiLogEntity> page(Long operatorId, LedgerRecordAiLogQueryForm form);

    LedgerRecordAiLogSummary summary(Long operatorId, LedgerRecordAiLogQueryForm form);
}
