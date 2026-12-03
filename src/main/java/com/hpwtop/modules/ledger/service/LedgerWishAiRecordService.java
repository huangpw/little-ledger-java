package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerWishAiRecordEntity;
import com.hpwtop.modules.ledger.model.form.LedgerWishAiRecordForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishAiRecordQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerWishAiRecordSummary;
import java.util.List;

public interface LedgerWishAiRecordService {
    Long add(Long operatorId, LedgerWishAiRecordForm form);

    void update(Long operatorId, LedgerWishAiRecordForm form);

    void delete(Long operatorId, List<Long> ids);

    LedgerWishAiRecordEntity info(Long operatorId, Long id);

    List<LedgerWishAiRecordEntity> list(Long operatorId, LedgerWishAiRecordQueryForm form);

    PageResult<LedgerWishAiRecordEntity> page(Long operatorId, LedgerWishAiRecordQueryForm form);

    LedgerWishAiRecordSummary summary(Long operatorId, LedgerWishAiRecordQueryForm form);
}
