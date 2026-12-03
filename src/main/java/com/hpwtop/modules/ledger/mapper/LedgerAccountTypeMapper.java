package com.hpwtop.modules.ledger.mapper;

import com.hpwtop.modules.ledger.model.entity.LedgerAccountTypeEntity;
import com.mybatisflex.core.BaseMapper;
import org.apache.ibatis.annotations.Param;

public interface LedgerAccountTypeMapper extends BaseMapper<LedgerAccountTypeEntity> {
    void lockForTreeWrite();

    int selectLongestDescendantPath(@Param("oldPath") String oldPath);

    void updateDescendantPaths(@Param("oldPath") String oldPath, @Param("newPath") String newPath,
        @Param("levelDelta") int levelDelta, @Param("operatorId") Long operatorId);
}
