package com.hpwtop.modules.ledger.mapper;

import com.hpwtop.modules.ledger.model.entity.LedgerWishVaultEntity;
import com.mybatisflex.core.BaseMapper;
import java.math.BigDecimal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface LedgerWishVaultMapper extends BaseMapper<LedgerWishVaultEntity> {
    BigDecimal adjustWishSavedAmount(
        @Param("wishId") Long wishId,
        @Param("delta") BigDecimal delta,
        @Param("operatorId") Long operatorId);
}
