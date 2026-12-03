package com.hpwtop.modules.ledger.mapper;

import com.hpwtop.modules.ledger.model.entity.LedgerIconEntity;
import com.mybatisflex.core.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface LedgerIconMapper extends BaseMapper<LedgerIconEntity> {
    List<String> selectDistinctGroups(@Param("scene") String scene, @Param("status") Integer status);
}
