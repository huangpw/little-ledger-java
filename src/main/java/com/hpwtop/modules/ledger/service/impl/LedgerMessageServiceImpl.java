package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.mapper.LedgerMessageMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerMessageEntity;
import com.hpwtop.modules.ledger.model.form.LedgerMessageForm;
import com.hpwtop.modules.ledger.model.form.LedgerMessageQueryForm;
import com.hpwtop.modules.ledger.service.LedgerMessageService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.UpdateEntity;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class LedgerMessageServiceImpl implements LedgerMessageService {
    private static final long DEFAULT_LEDGER_ID = 0L;
    private static final String DEFAULT_ICON_COLOR = "#006A42";
    private static final String DEFAULT_ICON_BG_COLOR = "#FFF1F2";
    private static final String DEFAULT_JUMP_TYPE = "none";

    private static final Set<Integer> TARGET_SCOPES = Set.of(1, 2);
    private static final Set<String> JUMP_TYPES = Set.of("none", "page", "tab", "webview");
    private static final Set<Integer> PUBLISH_STATUSES = Set.of(0, 1, 2);

    private final LedgerMessageMapper mapper;

    @Override
    @Transactional
    public Long add(Long operatorId, LedgerMessageForm form) {
        requireUser(operatorId);
        if (form == null) {
            throw new HpwtopException("请求参数不能为空", 400);
        }

        LedgerMessageEntity entity = validatedChanges(form, true);

        if (entity.getLedgerId() == null) {
            entity.setLedgerId(DEFAULT_LEDGER_ID);
        }
        if (entity.getIcon() == null) {
            entity.setIcon("");
        }
        if (!StringUtils.hasText(entity.getIconColor())) {
            entity.setIconColor(DEFAULT_ICON_COLOR);
        }
        if (!StringUtils.hasText(entity.getIconBgColor())) {
            entity.setIconBgColor(DEFAULT_ICON_BG_COLOR);
        }
        if (entity.getTargetScope() == null) {
            entity.setTargetScope(1);
        }
        if (!StringUtils.hasText(entity.getJumpType())) {
            entity.setJumpType(DEFAULT_JUMP_TYPE);
        }
        if (DEFAULT_JUMP_TYPE.equals(entity.getJumpType())) {
            entity.setJumpUrl("");
            entity.setJumpParams(new LinkedHashMap<>());
        } else {
            if (entity.getJumpUrl() == null) {
                entity.setJumpUrl("");
            }
            if (entity.getJumpParams() == null) {
                entity.setJumpParams(new LinkedHashMap<>());
            }
        }
        if (entity.getPublishStatus() == null) {
            entity.setPublishStatus(1);
        }
        if (entity.getPublishTime() == null) {
            entity.setPublishTime(OffsetDateTime.now());
        }

        entity.setId(null);
        entity.setIsDeleted(false);
        entity.setCreatedBy(operatorId);
        entity.setUpdatedBy(operatorId);
        mapper.insertSelective(entity);
        return entity.getId();
    }

    @Override
    @Transactional
    public void update(Long operatorId, LedgerMessageForm form) {
        requireUser(operatorId);
        if (form == null || form.getId() == null || form.getId() <= 0) {
            throw new HpwtopException("消息 ID 无效", 400);
        }

        LedgerMessageEntity current = findActiveMessage(form.getId());
        LedgerMessageEntity changes = validatedChanges(form, false);

        String effectiveJumpType = StringUtils.hasText(changes.getJumpType())
            ? changes.getJumpType()
            : current.getJumpType();
        if (DEFAULT_JUMP_TYPE.equals(effectiveJumpType)) {
            changes.setJumpUrl("");
            changes.setJumpParams(new LinkedHashMap<>());
        }

        changes.setUpdatedBy(operatorId);
        LedgerMessageEntity patch = UpdateEntity.ofNotNull(changes);
        if (form.getBizId() == null && current.getBizId() != null) {
            patch.setBizId(null);
        }
        mapper.updateByQuery(patch, true, activeMessages().eq(LedgerMessageEntity::getId, current.getId()));
    }

    @Override
    @Transactional
    public void delete(Long operatorId, List<Long> ids) {
        requireUser(operatorId);
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new HpwtopException("ids 必须包含有效的消息 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        QueryWrapper targetQuery = activeMessages().in(LedgerMessageEntity::getId, targetIds);
        List<LedgerMessageEntity> targets = mapper.selectListByQuery(targetQuery);
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分消息记录不存在", 404);
        }

        LedgerMessageEntity changes = new LedgerMessageEntity();
        changes.setIsDeleted(true);
        changes.setUpdatedBy(operatorId);
        mapper.updateByQuery(changes, true, targetQuery);
    }

    @Override
    public LedgerMessageEntity info(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("消息 ID 无效", 400);
        }
        return findActiveMessage(id);
    }

    @Override
    public List<LedgerMessageEntity> list(Long operatorId, LedgerMessageQueryForm form) {
        return mapper.selectListByQuery(listQuery(operatorId, form));
    }

    @Override
    public PageResult<LedgerMessageEntity> page(Long operatorId, LedgerMessageQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        Page<LedgerMessageEntity> result = mapper.paginate(page, size, listQuery(operatorId, form));
        return PageResult.of(result);
    }

    private LedgerMessageEntity findActiveMessage(Long id) {
        LedgerMessageEntity entity = mapper.selectOneByQuery(activeMessages().eq(LedgerMessageEntity::getId, id));
        if (entity == null) {
            throw new HpwtopException("消息记录不存在", 404);
        }
        return entity;
    }

    private void requireUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new HpwtopException("未登录", 401);
        }
    }

    private QueryWrapper activeMessages() {
        return QueryWrapper.create().eq(LedgerMessageEntity::getIsDeleted, false);
    }

    private QueryWrapper listQuery(Long operatorId, LedgerMessageQueryForm form) {
        requireUser(operatorId);
        QueryWrapper query = activeMessages();

        if (form != null) {
            validateLedgerId(form.getLedgerId());
            validateTargetScope(form.getTargetScope());
            validateJumpType(form.getJumpType());
            validatePublishStatus(form.getPublishStatus());

            query.eq(LedgerMessageEntity::getLedgerId, form.getLedgerId(), form.getLedgerId() != null)
                .eq(LedgerMessageEntity::getMsgType,
                    StringUtils.hasText(form.getMsgType()) ? form.getMsgType().strip() : null,
                    StringUtils.hasText(form.getMsgType()))
                .eq(LedgerMessageEntity::getTargetScope, form.getTargetScope(), form.getTargetScope() != null)
                .eq(LedgerMessageEntity::getJumpType,
                    StringUtils.hasText(form.getJumpType()) ? form.getJumpType().strip() : null,
                    StringUtils.hasText(form.getJumpType()))
                .eq(LedgerMessageEntity::getPublishStatus, form.getPublishStatus(), form.getPublishStatus() != null)
                .eq(LedgerMessageEntity::getBizId, form.getBizId(), form.getBizId() != null);

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                query.and(w -> {
                    w.like(LedgerMessageEntity::getTitle, kw)
                        .or(LedgerMessageEntity::getContent).like(kw)
                        .or(LedgerMessageEntity::getJumpUrl).like(kw);
                });
            }
        }
        applyOrder(query, form);
        return query;
    }

    private void applyOrder(QueryWrapper query, LedgerMessageQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "ledgerId" -> query.orderBy(LedgerMessageEntity::getLedgerId, asc);
                case "msgType" -> query.orderBy(LedgerMessageEntity::getMsgType, asc);
                case "targetScope" -> query.orderBy(LedgerMessageEntity::getTargetScope, asc);
                case "publishStatus" -> query.orderBy(LedgerMessageEntity::getPublishStatus, asc);
                case "publishTime" -> query.orderBy(LedgerMessageEntity::getPublishTime, asc);
                case "createdAt" -> query.orderBy(LedgerMessageEntity::getCreatedAt, asc);
                case "updatedAt" -> query.orderBy(LedgerMessageEntity::getUpdatedAt, asc);
                case "id" -> query.orderBy(LedgerMessageEntity::getId, asc);
                default -> query.orderBy(LedgerMessageEntity::getPublishTime, false);
            }
            query.orderBy(LedgerMessageEntity::getId, false);
            return;
        }
        query.orderBy(LedgerMessageEntity::getPublishTime, false)
            .orderBy(LedgerMessageEntity::getId, false);
    }

    private LedgerMessageEntity validatedChanges(LedgerMessageForm form, boolean creating) {
        LedgerMessageEntity changes = new LedgerMessageEntity();
        BeanUtils.copyProperties(form, changes);
        validateLedgerId(changes.getLedgerId());

        if (creating && !StringUtils.hasText(changes.getMsgType())) {
            throw new HpwtopException("消息类型必填", 400);
        }
        if (changes.getMsgType() != null) {
            String msgType = changes.getMsgType().strip();
            if (msgType.isEmpty()) {
                throw new HpwtopException("消息类型不能为空", 400);
            }
            validateLength(msgType, 32, "消息类型");
            changes.setMsgType(msgType);
        }

        if (creating && !StringUtils.hasText(changes.getTitle())) {
            throw new HpwtopException("消息标题必填", 400);
        }
        if (changes.getTitle() != null) {
            String title = changes.getTitle().strip();
            if (title.isEmpty()) {
                throw new HpwtopException("消息标题不能为空", 400);
            }
            validateLength(title, 100, "消息标题");
            changes.setTitle(title);
        }

        if (creating && !StringUtils.hasText(changes.getContent())) {
            throw new HpwtopException("消息正文必填", 400);
        }
        if (changes.getContent() != null) {
            String content = changes.getContent().strip();
            if (content.isEmpty()) {
                throw new HpwtopException("消息正文不能为空", 400);
            }
            validateLength(content, 500, "消息正文");
            changes.setContent(content);
        }

        if (changes.getIcon() != null) {
            String icon = changes.getIcon().strip();
            validateLength(icon, 128, "图标标识");
            changes.setIcon(icon);
        }
        if (changes.getIconColor() != null) {
            String color = changes.getIconColor().strip();
            validateLength(color, 32, "图标前景色");
            changes.setIconColor(color.isEmpty() ? DEFAULT_ICON_COLOR : color);
        }
        if (changes.getIconBgColor() != null) {
            String bgColor = changes.getIconBgColor().strip();
            validateLength(bgColor, 32, "图标背景色");
            changes.setIconBgColor(bgColor.isEmpty() ? DEFAULT_ICON_BG_COLOR : bgColor);
        }

        validateTargetScope(changes.getTargetScope());
        validateJumpType(changes.getJumpType());
        if (changes.getJumpType() != null) {
            changes.setJumpType(StringUtils.hasText(changes.getJumpType())
                ? changes.getJumpType().strip() : DEFAULT_JUMP_TYPE);
        }
        if (changes.getJumpUrl() != null) {
            String jumpUrl = changes.getJumpUrl().strip();
            validateLength(jumpUrl, 255, "跳转路径");
            changes.setJumpUrl(jumpUrl);
        }
        if (changes.getBizId() != null && changes.getBizId() <= 0) {
            throw new HpwtopException("关联业务 ID 无效", 400);
        }
        validatePublishStatus(changes.getPublishStatus());

        return changes;
    }

    private void validateLedgerId(Long ledgerId) {
        if (ledgerId != null && ledgerId < DEFAULT_LEDGER_ID) {
            throw new HpwtopException("所属账本 ID 不能为负数", 400);
        }
    }

    private void validateTargetScope(Integer targetScope) {
        if (targetScope != null && !TARGET_SCOPES.contains(targetScope)) {
            throw new HpwtopException("发送范围必须为 1（指定用户）或 2（全员广播）", 400);
        }
    }

    private void validateJumpType(String jumpType) {
        if (StringUtils.hasText(jumpType) && !JUMP_TYPES.contains(jumpType.strip())) {
            throw new HpwtopException("跳转方式必须为 none、page、tab 或 webview", 400);
        }
    }

    private void validatePublishStatus(Integer publishStatus) {
        if (publishStatus != null && !PUBLISH_STATUSES.contains(publishStatus)) {
            throw new HpwtopException("发布状态必须为 0（草稿）、1（已发布）或 2（已撤回）", 400);
        }
    }

    private void validateLength(String value, int maxLength, String label) {
        if (value != null && value.codePointCount(0, value.length()) > maxLength) {
            throw new HpwtopException(label + "不能超过 " + maxLength + " 个字符", 400);
        }
    }
}
