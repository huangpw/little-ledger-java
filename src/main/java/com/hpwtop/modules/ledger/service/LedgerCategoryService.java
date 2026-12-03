package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerCategoryEntity;
import com.hpwtop.modules.ledger.model.form.LedgerCategoryForm;
import com.hpwtop.modules.ledger.model.form.LedgerCategoryQueryForm;
import java.util.List;

public interface LedgerCategoryService {
    Long add(Long operatorId, LedgerCategoryForm form);

    void update(Long operatorId, LedgerCategoryForm form);

    void delete(Long operatorId, List<Long> ids);

    LedgerCategoryEntity info(Long operatorId, Long id);

    List<LedgerCategoryEntity> list(Long operatorId, LedgerCategoryQueryForm form);

    PageResult<LedgerCategoryEntity> page(Long operatorId, LedgerCategoryQueryForm form);

    List<LedgerCategoryEntity> tree(Long operatorId);

    List<LedgerCategoryEntity> tree(Long operatorId, LedgerCategoryQueryForm form);
}
