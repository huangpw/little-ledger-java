package com.hpwtop.modules.ledger.mapper;

import com.hpwtop.modules.ledger.model.entity.LedgerRecordAiLogEntity;
import com.mybatisflex.core.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface LedgerRecordAiLogMapper extends BaseMapper<LedgerRecordAiLogEntity> {
    Long lockRecord(@Param("id") Long id);
}
