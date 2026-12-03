package com.hpwtop.modules.ledger.mapper;

import com.hpwtop.modules.ledger.model.entity.LedgerAccountEntity;
import com.mybatisflex.core.BaseMapper;
import org.apache.ibatis.annotations.Param;

public interface LedgerAccountMapper extends BaseMapper<LedgerAccountEntity> {
    void lockAccountTypes();

    void lockOwner(@Param("userId") Long userId);

    void clearDefault(@Param("userId") Long userId, @Param("operatorId") Long operatorId,
        @Param("excludeId") Long excludeId);
}
