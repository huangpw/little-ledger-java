package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerWishEntity;
import com.hpwtop.modules.ledger.model.form.LedgerWishForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerWishDetailVO;
import com.hpwtop.modules.ledger.model.vo.LedgerWishSummary;
import java.util.List;

public interface LedgerWishService {
    Long add(Long operatorId, LedgerWishForm form);

    void update(Long operatorId, LedgerWishForm form);

    /**
     * 多表同时保存：先保存心愿主表获取主键 ID，再同步保存多平台商品链接与比价子表。
     */
    Long saveWithLinks(Long operatorId, LedgerWishForm form);

    void delete(Long operatorId, List<Long> ids);

    LedgerWishEntity info(Long operatorId, Long id);

    /**
     * 查询心愿详情及嵌套的多平台商品链接与比价明细列表。
     */
    LedgerWishDetailVO infoWithLinks(Long operatorId, Long id);

    List<LedgerWishEntity> list(Long operatorId, LedgerWishQueryForm form);

    PageResult<LedgerWishEntity> page(Long operatorId, LedgerWishQueryForm form);

    LedgerWishSummary summary(Long operatorId, LedgerWishQueryForm form);
}
