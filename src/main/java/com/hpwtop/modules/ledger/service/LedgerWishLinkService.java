package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerWishLinkEntity;
import com.hpwtop.modules.ledger.model.form.LedgerWishLinkForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishLinkQueryForm;
import java.util.List;

public interface LedgerWishLinkService {
    Long add(Long operatorId, LedgerWishLinkForm form);

    void update(Long operatorId, LedgerWishLinkForm form);

    void delete(Long operatorId, List<Long> ids);

    LedgerWishLinkEntity info(Long operatorId, Long id);

    List<LedgerWishLinkEntity> list(Long operatorId, LedgerWishLinkQueryForm form);

    PageResult<LedgerWishLinkEntity> page(Long operatorId, LedgerWishLinkQueryForm form);

    /**
     * 在同一事务中全量同步某心愿下的多平台商品链接与比价记录。
     */
    void syncWishLinks(Long operatorId, Long ownerUserId, Long wishId, List<LedgerWishLinkForm> links);
}
