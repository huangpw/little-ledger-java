package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.mapper.LedgerAiPromptMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerAiPromptEntity;
import com.hpwtop.modules.ledger.model.form.LedgerAiPromptForm;
import com.hpwtop.modules.ledger.model.form.LedgerAiPromptQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerAiPromptSummary;
import com.hpwtop.modules.ledger.service.LedgerAiPromptService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.UpdateEntity;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class LedgerAiPromptServiceImpl implements LedgerAiPromptService {
    private static final BigDecimal DEFAULT_TEMPERATURE = new BigDecimal("0.20");
    private static final BigDecimal MAX_TEMPERATURE = new BigDecimal("2.00");
    private static final Set<Integer> STATUSES = Set.of(0, 1);
    private static final Set<String> BUILTIN_CODES = Set.of("bill_ocr", "wish_item_recognize", "wish_link_parse");

    private final LedgerAiPromptMapper mapper;

    @Override
    @Transactional
    public Long add(Long operatorId, LedgerAiPromptForm form) {
        requireUser(operatorId);
        if (form == null) {
            throw new HpwtopException("请求参数不能为空", 400);
        }

        LedgerAiPromptEntity entity = validatedChanges(form, true);
        ensureUniqueCode(entity.getPromptCode(), null);

        if (entity.getModelName() == null) {
            entity.setModelName("");
        }
        if (entity.getSystemPrompt() == null) {
            entity.setSystemPrompt("");
        }
        if (entity.getUserPrompt() == null) {
            entity.setUserPrompt("");
        }
        if (entity.getTemperature() == null) {
            entity.setTemperature(DEFAULT_TEMPERATURE);
        }
        if (entity.getStatus() == null) {
            entity.setStatus(1);
        }
        if (entity.getRemark() == null) {
            entity.setRemark("");
        }

        entity.setId(null);
        entity.setIsDeleted(false);
        mapper.insertSelective(entity);
        return entity.getId();
    }

    @Override
    @Transactional
    public void update(Long operatorId, LedgerAiPromptForm form) {
        requireUser(operatorId);
        if (form == null || form.getId() == null || form.getId() <= 0) {
            throw new HpwtopException("AI 提示词 ID 无效", 400);
        }

        LedgerAiPromptEntity current = findActivePrompt(form.getId());
        LedgerAiPromptEntity changes = validatedChanges(form, false);

        if (StringUtils.hasText(changes.getPromptCode())
            && !changes.getPromptCode().equals(current.getPromptCode())) {
            if (BUILTIN_CODES.contains(current.getPromptCode())) {
                throw new HpwtopException("内置场景编码 " + current.getPromptCode() + " 不可修改", 400);
            }
            ensureUniqueCode(changes.getPromptCode(), current.getId());
        }

        LedgerAiPromptEntity patch = UpdateEntity.ofNotNull(changes);
        mapper.updateByQuery(patch, true, activePrompts().eq(LedgerAiPromptEntity::getId, current.getId()));
    }

    @Override
    @Transactional
    public void delete(Long operatorId, List<Long> ids) {
        requireUser(operatorId);
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new HpwtopException("ids 必须包含有效的 AI 提示词 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        QueryWrapper targetQuery = activePrompts().in(LedgerAiPromptEntity::getId, targetIds);
        List<LedgerAiPromptEntity> targets = mapper.selectListByQuery(targetQuery);
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分 AI 提示词记录不存在", 404);
        }
        for (LedgerAiPromptEntity target : targets) {
            if (BUILTIN_CODES.contains(target.getPromptCode())) {
                throw new HpwtopException("内置 AI 提示词 " + target.getPromptCode() + " 不可删除", 400);
            }
        }

        LedgerAiPromptEntity changes = new LedgerAiPromptEntity();
        changes.setIsDeleted(true);
        mapper.updateByQuery(changes, true, targetQuery);
    }

    @Override
    public LedgerAiPromptEntity info(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("AI 提示词 ID 无效", 400);
        }
        return findActivePrompt(id);
    }

    @Override
    public LedgerAiPromptEntity getByCode(Long operatorId, String promptCode) {
        requireUser(operatorId);
        if (!StringUtils.hasText(promptCode)) {
            throw new HpwtopException("场景编码不能为空", 400);
        }
        LedgerAiPromptEntity entity = mapper.selectOneByQuery(activePrompts()
            .eq(LedgerAiPromptEntity::getPromptCode, promptCode.strip())
            .eq(LedgerAiPromptEntity::getStatus, 1));
        if (entity == null) {
            throw new HpwtopException("未找到启用中的 AI 提示词配置", 404);
        }
        return entity;
    }

    @Override
    public List<LedgerAiPromptEntity> list(Long operatorId, LedgerAiPromptQueryForm form) {
        return mapper.selectListByQuery(listQuery(operatorId, form, true));
    }

    @Override
    public PageResult<LedgerAiPromptEntity> page(Long operatorId, LedgerAiPromptQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        Page<LedgerAiPromptEntity> result = mapper.paginate(page, size, listQuery(operatorId, form, true));
        return PageResult.of(result);
    }

    @Override
    public LedgerAiPromptSummary summary(Long operatorId, LedgerAiPromptQueryForm form) {
        List<LedgerAiPromptEntity> allMatched = mapper.selectListByQuery(listQuery(operatorId, form, false));
        long enabledCount = 0;
        long disabledCount = 0;
        for (LedgerAiPromptEntity item : allMatched) {
            if (Integer.valueOf(1).equals(item.getStatus())) {
                enabledCount++;
            } else {
                disabledCount++;
            }
        }
        return new LedgerAiPromptSummary(allMatched.size(), enabledCount, disabledCount);
    }

    private void ensureUniqueCode(String promptCode, Long excludeId) {
        QueryWrapper query = activePrompts().eq(LedgerAiPromptEntity::getPromptCode, promptCode);
        if (excludeId != null) {
            query.ne(LedgerAiPromptEntity::getId, excludeId);
        }
        if (mapper.selectCountByQuery(query) > 0) {
            throw new HpwtopException("场景编码 " + promptCode + " 已存在", 409);
        }
    }

    private LedgerAiPromptEntity findActivePrompt(Long id) {
        LedgerAiPromptEntity entity = mapper.selectOneByQuery(activePrompts().eq(LedgerAiPromptEntity::getId, id));
        if (entity == null) {
            throw new HpwtopException("AI 提示词记录不存在", 404);
        }
        return entity;
    }

    private void requireUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new HpwtopException("未登录", 401);
        }
    }

    private QueryWrapper activePrompts() {
        return QueryWrapper.create().eq(LedgerAiPromptEntity::getIsDeleted, false);
    }

    private QueryWrapper listQuery(Long operatorId, LedgerAiPromptQueryForm form, boolean applyStatusFilter) {
        requireUser(operatorId);
        QueryWrapper query = activePrompts();

        if (form != null) {
            validateStatus(form.getStatus());

            query.eq(LedgerAiPromptEntity::getPromptCode,
                    StringUtils.hasText(form.getPromptCode()) ? form.getPromptCode().strip() : null,
                    StringUtils.hasText(form.getPromptCode()))
                .like(LedgerAiPromptEntity::getModelName,
                    StringUtils.hasText(form.getModelName()) ? form.getModelName().strip() : null,
                    StringUtils.hasText(form.getModelName()));

            if (applyStatusFilter && form.getStatus() != null) {
                query.eq(LedgerAiPromptEntity::getStatus, form.getStatus());
            }

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                query.and(w -> {
                    w.like(LedgerAiPromptEntity::getPromptCode, kw)
                        .or(LedgerAiPromptEntity::getPromptName).like(kw)
                        .or(LedgerAiPromptEntity::getModelName).like(kw)
                        .or(LedgerAiPromptEntity::getRemark).like(kw);
                });
            }
        }
        applyOrder(query, form);
        return query;
    }

    private void applyOrder(QueryWrapper query, LedgerAiPromptQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "promptCode" -> query.orderBy(LedgerAiPromptEntity::getPromptCode, asc);
                case "promptName" -> query.orderBy(LedgerAiPromptEntity::getPromptName, asc);
                case "temperature" -> query.orderBy(LedgerAiPromptEntity::getTemperature, asc);
                case "status" -> query.orderBy(LedgerAiPromptEntity::getStatus, asc);
                case "createdAt" -> query.orderBy(LedgerAiPromptEntity::getCreatedAt, asc);
                case "updatedAt" -> query.orderBy(LedgerAiPromptEntity::getUpdatedAt, asc);
                case "id" -> query.orderBy(LedgerAiPromptEntity::getId, asc);
                default -> query.orderBy(LedgerAiPromptEntity::getUpdatedAt, false);
            }
            query.orderBy(LedgerAiPromptEntity::getId, false);
            return;
        }
        query.orderBy(LedgerAiPromptEntity::getUpdatedAt, false)
            .orderBy(LedgerAiPromptEntity::getId, false);
    }

    private LedgerAiPromptEntity validatedChanges(LedgerAiPromptForm form, boolean creating) {
        LedgerAiPromptEntity changes = new LedgerAiPromptEntity();
        BeanUtils.copyProperties(form, changes);

        if (creating && !StringUtils.hasText(changes.getPromptCode())) {
            throw new HpwtopException("场景唯一编码必填", 400);
        }
        if (changes.getPromptCode() != null) {
            String code = changes.getPromptCode().strip();
            if (code.isEmpty()) {
                throw new HpwtopException("场景唯一编码不能为空", 400);
            }
            validateLength(code, 64, "场景唯一编码");
            changes.setPromptCode(code);
        }

        if (creating && !StringUtils.hasText(changes.getPromptName())) {
            throw new HpwtopException("提示词名称必填", 400);
        }
        if (changes.getPromptName() != null) {
            String name = changes.getPromptName().strip();
            if (name.isEmpty()) {
                throw new HpwtopException("提示词名称不能为空", 400);
            }
            validateLength(name, 64, "提示词名称");
            changes.setPromptName(name);
        }

        if (changes.getModelName() != null) {
            String model = changes.getModelName().strip();
            validateLength(model, 64, "指定模型名");
            changes.setModelName(model);
        }
        if (changes.getTemperature() != null) {
            BigDecimal temp = changes.getTemperature();
            if (temp.signum() < 0
                || temp.compareTo(MAX_TEMPERATURE) > 0
                || temp.stripTrailingZeros().scale() > 2) {
                throw new HpwtopException("采样温度必须在 0.00 ~ 2.00 之间，最多保留两位小数", 400);
            }
        }
        validateStatus(changes.getStatus());
        if (changes.getRemark() != null) {
            String remark = changes.getRemark().strip();
            validateLength(remark, 255, "备注");
            changes.setRemark(remark);
        }
        return changes;
    }

    private void validateStatus(Integer status) {
        if (status != null && !STATUSES.contains(status)) {
            throw new HpwtopException("状态必须为 1（启用）或 0（停用）", 400);
        }
    }

    private void validateLength(String value, int maxLength, String label) {
        if (value != null && value.codePointCount(0, value.length()) > maxLength) {
            throw new HpwtopException(label + "不能超过 " + maxLength + " 个字符", 400);
        }
    }
}
