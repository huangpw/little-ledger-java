package com.hpwtop.modules.ledger.mapper;

import com.hpwtop.modules.ledger.model.entity.LedgerMessageUserEntity;
import com.mybatisflex.core.BaseMapper;
import java.time.OffsetDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface LedgerMessageUserMapper extends BaseMapper<LedgerMessageUserEntity> {
    Long upsertReadStatus(
        @Param("ledgerId") Long ledgerId,
        @Param("messageId") Long messageId,
        @Param("userId") Long userId,
        @Param("isRead") boolean isRead,
        @Param("readAt") OffsetDateTime readAt);
}
