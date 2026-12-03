package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerAiPromptEntity;
import com.hpwtop.modules.ledger.model.form.LedgerAiPromptForm;
import com.hpwtop.modules.ledger.model.form.LedgerAiPromptQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerAiPromptSummary;
import java.util.List;

public interface LedgerAiPromptService {
    Long add(Long operatorId, LedgerAiPromptForm form);

    void update(Long operatorId, LedgerAiPromptForm form);

    void delete(Long operatorId, List<Long> ids);

    LedgerAiPromptEntity info(Long operatorId, Long id);

    LedgerAiPromptEntity getByCode(Long operatorId, String promptCode);

    List<LedgerAiPromptEntity> list(Long operatorId, LedgerAiPromptQueryForm form);

    PageResult<LedgerAiPromptEntity> page(Long operatorId, LedgerAiPromptQueryForm form);

    LedgerAiPromptSummary summary(Long operatorId, LedgerAiPromptQueryForm form);
}
