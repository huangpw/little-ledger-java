package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.mapper.LedgerMessageMapper;
import com.hpwtop.modules.ledger.mapper.LedgerMessageUserMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerMessageEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerMessageUserEntity;
import com.hpwtop.modules.ledger.model.form.LedgerMessageUserForm;
import com.hpwtop.modules.ledger.model.form.LedgerMessageUserQueryForm;
import com.hpwtop.modules.ledger.service.LedgerMessageUserService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.UpdateEntity;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class LedgerMessageUserServiceImpl implements LedgerMessageUserService {
    private static final long DEFAULT_LEDGER_ID = 0L;

    private final LedgerMessageUserMapper mapper;
    private final LedgerMessageMapper messageMapper;
    private final DataScopeHelper dataScopeHelper;

    @Override
    @Transactional
    public Long add(Long operatorId, LedgerMessageUserForm form) {
        requireUser(operatorId);
        if (form == null || form.getMessageId() == null || form.getMessageId() <= 0) {
            throw new HpwtopException("消息 ID 无效", 400);
        }
        LedgerMessageEntity message = ensureMessageExists(form.getMessageId());
        validateLedgerId(form.getLedgerId());
        long ledgerId = resolveLedgerId(form.getLedgerId(), message);

        boolean admin = isAdminUser();
        long targetUserId = (admin && form.getUserId() != null && form.getUserId() > 0)
            ? form.getUserId()
            : operatorId;
        dataScopeHelper.assertCanAccessUser(operatorId, targetUserId);

        long activeCount = mapper.selectCountByQuery(activeRecords()
            .eq(LedgerMessageUserEntity::getMessageId, form.getMessageId())
            .eq(LedgerMessageUserEntity::getUserId, targetUserId));
        if (activeCount > 0) {
            throw new HpwtopException("该用户已存在此消息的阅读记录", 409);
        }

        boolean isRead = Boolean.TRUE.equals(form.getIsRead());
        OffsetDateTime readAt = isRead
            ? (form.getReadAt() != null ? form.getReadAt() : OffsetDateTime.now())
            : null;

        return mapper.upsertReadStatus(ledgerId, form.getMessageId(), targetUserId, isRead, readAt);
    }

    @Override
    @Transactional
    public void update(Long operatorId, LedgerMessageUserForm form) {
        requireUser(operatorId);
        if (form == null || form.getId() == null || form.getId() <= 0) {
            throw new HpwtopException("阅读记录 ID 无效", 400);
        }

        boolean admin = isAdminUser();
        LedgerMessageUserEntity current = findRecordForAccess(form.getId(), operatorId, admin);

        Long nextMessageId = form.getMessageId() != null ? form.getMessageId() : current.getMessageId();
        if (nextMessageId == null || nextMessageId <= 0) {
            throw new HpwtopException("消息 ID 无效", 400);
        }
        LedgerMessageEntity targetMessage = null;
        if (!nextMessageId.equals(current.getMessageId())) {
            targetMessage = ensureMessageExists(nextMessageId);
        }
        validateLedgerId(form.getLedgerId());
        Long nextLedgerId = form.getLedgerId() != null
            ? form.getLedgerId()
            : (targetMessage != null ? resolveLedgerId(null, targetMessage) : current.getLedgerId());

        Long nextUserId = (admin && form.getUserId() != null && form.getUserId() > 0)
            ? form.getUserId()
            : current.getUserId();
        dataScopeHelper.assertCanAccessUser(operatorId, nextUserId);

        if (!nextMessageId.equals(current.getMessageId()) || !nextUserId.equals(current.getUserId())) {
            long duplicate = mapper.selectCountByQuery(QueryWrapper.create()
                .eq(LedgerMessageUserEntity::getMessageId, nextMessageId)
                .eq(LedgerMessageUserEntity::getUserId, nextUserId)
                .ne(LedgerMessageUserEntity::getId, current.getId()));
            if (duplicate > 0) {
                throw new HpwtopException("该用户与目标消息的阅读记录已存在", 409);
            }
        }

        boolean nextIsRead = form.getIsRead() != null
            ? form.getIsRead()
            : Boolean.TRUE.equals(current.getIsRead());
        OffsetDateTime nextReadAt = nextIsRead
            ? (form.getReadAt() != null
                ? form.getReadAt()
                : (current.getReadAt() != null ? current.getReadAt() : OffsetDateTime.now()))
            : null;

        LedgerMessageUserEntity changes = new LedgerMessageUserEntity();
        changes.setLedgerId(nextLedgerId != null ? nextLedgerId : DEFAULT_LEDGER_ID);
        changes.setMessageId(nextMessageId);
        changes.setUserId(nextUserId);
        changes.setIsRead(nextIsRead);
        changes.setReadAt(nextReadAt);

        LedgerMessageUserEntity patch = UpdateEntity.ofNotNull(changes);
        if (!nextIsRead) {
            patch.setReadAt(null);
        }
        mapper.updateByQuery(patch, true, activeRecords().eq(LedgerMessageUserEntity::getId, current.getId()));
    }

    @Override
    @Transactional
    public void delete(Long operatorId, List<Long> ids) {
        requireUser(operatorId);
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new HpwtopException("ids 必须包含有效的阅读记录 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        QueryWrapper targetQuery = scopedRecords(operatorId).in(LedgerMessageUserEntity::getId, targetIds);

        List<LedgerMessageUserEntity> targets = mapper.selectListByQuery(targetQuery);
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分消息阅读记录不存在", 404);
        }

        LedgerMessageUserEntity changes = new LedgerMessageUserEntity();
        changes.setIsDeleted(true);
        mapper.updateByQuery(changes, true, targetQuery);
    }

    @Override
    public LedgerMessageUserEntity info(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("阅读记录 ID 无效", 400);
        }
        LedgerMessageUserEntity entity = findRecordForAccess(id, operatorId, isAdminUser());
        populateMessageDetails(List.of(entity));
        return entity;
    }

    @Override
    public List<LedgerMessageUserEntity> list(Long operatorId, LedgerMessageUserQueryForm form) {
        List<LedgerMessageUserEntity> records = mapper.selectListByQuery(listQuery(operatorId, form));
        populateMessageDetails(records);
        return records;
    }

    @Override
    public PageResult<LedgerMessageUserEntity> page(Long operatorId, LedgerMessageUserQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        Page<LedgerMessageUserEntity> result = mapper.paginate(page, size, listQuery(operatorId, form));
        populateMessageDetails(result.getRecords());
        return PageResult.of(result);
    }

    @Override
    @Transactional
    public Long markRead(Long operatorId, LedgerMessageUserForm form) {
        requireUser(operatorId);
        if (form == null || form.getMessageId() == null || form.getMessageId() <= 0) {
            throw new HpwtopException("消息 ID 无效", 400);
        }
        LedgerMessageEntity message = ensureMessageExists(form.getMessageId());
        validateLedgerId(form.getLedgerId());
        long ledgerId = resolveLedgerId(form.getLedgerId(), message);

        boolean admin = isAdminUser();
        long targetUserId = (admin && form.getUserId() != null && form.getUserId() > 0)
            ? form.getUserId()
            : operatorId;
        dataScopeHelper.assertCanAccessUser(operatorId, targetUserId);
        boolean isRead = form.getIsRead() == null || form.getIsRead();
        OffsetDateTime readAt = isRead
            ? (form.getReadAt() != null ? form.getReadAt() : OffsetDateTime.now())
            : null;
        return mapper.upsertReadStatus(ledgerId, form.getMessageId(), targetUserId, isRead, readAt);
    }

    private LedgerMessageEntity ensureMessageExists(Long messageId) {
        LedgerMessageEntity message = messageMapper.selectOneByQuery(QueryWrapper.create()
            .eq(LedgerMessageEntity::getId, messageId)
            .eq(LedgerMessageEntity::getIsDeleted, false));
        if (message == null) {
            throw new HpwtopException("关联消息不存在", 404);
        }
        return message;
    }

    private void validateLedgerId(Long ledgerId) {
        if (ledgerId != null && ledgerId < DEFAULT_LEDGER_ID) {
            throw new HpwtopException("所属账本 ID 不能为负数", 400);
        }
    }

    private long resolveLedgerId(Long requestedLedgerId, LedgerMessageEntity message) {
        if (requestedLedgerId != null) {
            return requestedLedgerId;
        }
        if (message != null && message.getLedgerId() != null && message.getLedgerId() >= DEFAULT_LEDGER_ID) {
            return message.getLedgerId();
        }
        return DEFAULT_LEDGER_ID;
    }

    private void populateMessageDetails(List<LedgerMessageUserEntity> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        Set<Long> messageIds = new HashSet<>();
        for (LedgerMessageUserEntity item : records) {
            if (item.getMessageId() != null) {
                messageIds.add(item.getMessageId());
            }
        }
        if (messageIds.isEmpty()) {
            return;
        }
        Map<Long, LedgerMessageEntity> messageMap = new HashMap<>();
        for (LedgerMessageEntity msg : messageMapper.selectListByIds(messageIds)) {
            messageMap.put(msg.getId(), msg);
        }
        for (LedgerMessageUserEntity item : records) {
            LedgerMessageEntity msg = messageMap.get(item.getMessageId());
            if (msg != null) {
                item.setMessageTitle(msg.getTitle());
                item.setMsgType(msg.getMsgType());
                item.setTargetScope(msg.getTargetScope());
                item.setPublishStatus(msg.getPublishStatus());
            }
        }
    }

    private LedgerMessageUserEntity findRecordForAccess(Long id, Long operatorId, boolean admin) {
        QueryWrapper query = scopedRecords(operatorId).eq(LedgerMessageUserEntity::getId, id);
        LedgerMessageUserEntity entity = mapper.selectOneByQuery(query);
        if (entity == null) {
            throw new HpwtopException("消息阅读记录不存在", 404);
        }
        return entity;
    }

    private boolean isAdminUser() {
        return HpwtopSecurityUtil.getCurrentUserType() == UserTypeEnum.ADMIN;
    }

    private void requireUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new HpwtopException("未登录", 401);
        }
    }

    private QueryWrapper activeRecords() {
        return QueryWrapper.create().eq(LedgerMessageUserEntity::getIsDeleted, false);
    }

    private QueryWrapper scopedRecords(Long userId) {
        requireUser(userId);
        QueryWrapper query = activeRecords();
        dataScopeHelper.applyUserScope(query, userId, LedgerMessageUserEntity::getUserId, LedgerMessageUserEntity::getId);
        return query;
    }

    private QueryWrapper listQuery(Long operatorId, LedgerMessageUserQueryForm form) {
        requireUser(operatorId);
        boolean admin = isAdminUser();
        QueryWrapper query = scopedRecords(operatorId);

        if (form != null) {
            validateLedgerId(form.getLedgerId());
            if (admin && form.getUserId() != null) {
                if (form.getUserId() <= 0) {
                    throw new HpwtopException("用户 ID 无效", 400);
                }
                query.eq(LedgerMessageUserEntity::getUserId, form.getUserId());
            }
            query.eq(LedgerMessageUserEntity::getLedgerId, form.getLedgerId(), form.getLedgerId() != null)
                .eq(LedgerMessageUserEntity::getMessageId, form.getMessageId(), form.getMessageId() != null)
                .eq(LedgerMessageUserEntity::getIsRead, form.getIsRead(), form.getIsRead() != null);

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                Long numericKw = parsePositiveLong(kw);
                List<LedgerMessageEntity> matchedMessages = messageMapper.selectListByQuery(
                    QueryWrapper.create()
                        .eq(LedgerMessageEntity::getIsDeleted, false)
                        .like(LedgerMessageEntity::getTitle, kw));
                Set<Long> matchedMsgIds = new HashSet<>();
                for (LedgerMessageEntity msg : matchedMessages) {
                    if (msg.getId() != null) {
                        matchedMsgIds.add(msg.getId());
                    }
                }

                if (numericKw != null && !matchedMsgIds.isEmpty()) {
                    query.and(w -> {
                        w.eq(LedgerMessageUserEntity::getUserId, numericKw)
                            .or(LedgerMessageUserEntity::getMessageId).eq(numericKw)
                            .or(LedgerMessageUserEntity::getMessageId).in(matchedMsgIds);
                    });
                } else if (numericKw != null) {
                    query.and(w -> {
                        w.eq(LedgerMessageUserEntity::getUserId, numericKw)
                            .or(LedgerMessageUserEntity::getMessageId).eq(numericKw);
                    });
                } else if (!matchedMsgIds.isEmpty()) {
                    query.in(LedgerMessageUserEntity::getMessageId, matchedMsgIds);
                } else {
                    query.eq(LedgerMessageUserEntity::getId, -1L);
                }
            }
        }

        applyOrder(query, form);
        return query;
    }

    private Long parsePositiveLong(String value) {
        try {
            long parsed = Long.parseLong(value);
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private void applyOrder(QueryWrapper query, LedgerMessageUserQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "ledgerId" -> query.orderBy(LedgerMessageUserEntity::getLedgerId, asc);
                case "messageId" -> query.orderBy(LedgerMessageUserEntity::getMessageId, asc);
                case "userId" -> query.orderBy(LedgerMessageUserEntity::getUserId, asc);
                case "isRead" -> query.orderBy(LedgerMessageUserEntity::getIsRead, asc);
                case "readAt" -> query.orderBy(LedgerMessageUserEntity::getReadAt, asc);
                case "createdAt" -> query.orderBy(LedgerMessageUserEntity::getCreatedAt, asc);
                case "updatedAt" -> query.orderBy(LedgerMessageUserEntity::getUpdatedAt, asc);
                case "id" -> query.orderBy(LedgerMessageUserEntity::getId, asc);
                default -> query.orderBy(LedgerMessageUserEntity::getId, false);
            }
            query.orderBy(LedgerMessageUserEntity::getId, false);
            return;
        }
        query.orderBy(LedgerMessageUserEntity::getCreatedAt, false)
            .orderBy(LedgerMessageUserEntity::getId, false);
    }
}
