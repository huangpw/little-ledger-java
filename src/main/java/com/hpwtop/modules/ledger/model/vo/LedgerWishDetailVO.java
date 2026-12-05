package com.hpwtop.modules.ledger.model.vo;

import com.hpwtop.modules.ledger.model.entity.LedgerWishEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerWishLinkEntity;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class LedgerWishDetailVO extends LedgerWishEntity {
    /** 多平台商品链接与比价明细列表。 */
    private List<LedgerWishLinkEntity> links;
}
