package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerWishEntity;
import com.hpwtop.modules.ledger.model.form.LedgerWishForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerWishSummary;
import java.util.List;

public interface LedgerWishService {
    Long add(Long operatorId, LedgerWishForm form);

    void update(Long operatorId, LedgerWishForm form);

    void delete(Long operatorId, List<Long> ids);

    LedgerWishEntity info(Long operatorId, Long id);

    List<LedgerWishEntity> list(Long operatorId, LedgerWishQueryForm form);

    PageResult<LedgerWishEntity> page(Long operatorId, LedgerWishQueryForm form);

    LedgerWishSummary summary(Long operatorId, LedgerWishQueryForm form);
}
