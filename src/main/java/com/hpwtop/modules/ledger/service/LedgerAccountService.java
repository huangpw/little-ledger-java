package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountEntity;
import com.hpwtop.modules.ledger.model.form.LedgerAccountForm;
import com.hpwtop.modules.ledger.model.form.LedgerAccountQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerAccountGroup;
import java.util.List;

public interface LedgerAccountService {
    Long add(Long userId, LedgerAccountForm form);

    void update(Long userId, LedgerAccountForm form);

    void delete(Long userId, List<Long> ids);

    LedgerAccountEntity info(Long userId, Long id);

    List<LedgerAccountEntity> list(Long userId, LedgerAccountQueryForm form);

    PageResult<LedgerAccountEntity> page(Long userId, LedgerAccountQueryForm form);

    List<LedgerAccountGroup> tree(Long userId, LedgerAccountQueryForm form);
}
