package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerIconEntity;
import com.hpwtop.modules.ledger.model.form.LedgerIconForm;
import com.hpwtop.modules.ledger.model.form.LedgerIconQueryForm;
import java.util.List;

public interface LedgerIconService {
    Long add(LedgerIconForm form);

    void update(LedgerIconForm form);

    void delete(List<Long> ids);

    LedgerIconEntity info(Long id);

    List<LedgerIconEntity> list(LedgerIconQueryForm form);

    PageResult<LedgerIconEntity> page(LedgerIconQueryForm form);

    List<String> groups(String scene, Integer status);
}
