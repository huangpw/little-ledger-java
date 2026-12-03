package com.hpwtop.modules.ledger.mapper;

import com.hpwtop.modules.ledger.model.entity.LedgerTransferEntity;
import com.mybatisflex.core.BaseMapper;
import java.math.BigDecimal;
import org.apache.ibatis.annotations.Param;

public interface LedgerTransferMapper extends BaseMapper<LedgerTransferEntity> {
    /**
     * 原子调整账户余额并返回调整后的最新余额快照
     */
    BigDecimal adjustAccountBalance(@Param("accountId") Long accountId,
        @Param("delta") BigDecimal delta,
        @Param("operatorId") Long operatorId);
}
