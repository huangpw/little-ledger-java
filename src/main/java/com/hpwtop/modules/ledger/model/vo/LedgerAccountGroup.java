package com.hpwtop.modules.ledger.model.vo;

import com.hpwtop.modules.ledger.model.entity.LedgerAccountEntity;
import java.util.List;

public record LedgerAccountGroup(
    /** 资金账户分组所属的大类 ID。 */
    Long parentTypeId,
    /** 资金账户分组名称。 */
    String typeName,
    /** 该分组下的资金账户列表。 */
    List<LedgerAccountEntity> accounts
) {
}
