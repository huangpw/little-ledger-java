package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerWishVaultEntity;
import com.hpwtop.modules.ledger.model.form.LedgerWishVaultForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishVaultQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerWishVaultSummary;
import java.util.List;

public interface LedgerWishVaultService {
    Long add(Long operatorId, LedgerWishVaultForm form);

    void update(Long operatorId, LedgerWishVaultForm form);

    void delete(Long operatorId, List<Long> ids);

    LedgerWishVaultEntity info(Long operatorId, Long id);

    List<LedgerWishVaultEntity> list(Long operatorId, LedgerWishVaultQueryForm form);

    PageResult<LedgerWishVaultEntity> page(Long operatorId, LedgerWishVaultQueryForm form);

    LedgerWishVaultSummary summary(Long operatorId, LedgerWishVaultQueryForm form);
}
