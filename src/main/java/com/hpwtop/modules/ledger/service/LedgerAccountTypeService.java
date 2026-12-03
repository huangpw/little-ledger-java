package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountTypeEntity;
import com.hpwtop.modules.ledger.model.form.LedgerAccountTypeForm;
import com.hpwtop.modules.ledger.model.form.LedgerAccountTypeQueryForm;
import java.util.List;

public interface LedgerAccountTypeService {
    Long add(LedgerAccountTypeForm form, Long operatorId);

    void update(LedgerAccountTypeForm form, Long operatorId);

    void delete(List<Long> ids, Long operatorId);

    LedgerAccountTypeEntity info(Long id);

    List<LedgerAccountTypeEntity> list(LedgerAccountTypeQueryForm form);

    PageResult<LedgerAccountTypeEntity> page(LedgerAccountTypeQueryForm form);

    List<LedgerAccountTypeEntity> tree();

    List<LedgerAccountTypeEntity> tree(LedgerAccountTypeQueryForm form);
}
