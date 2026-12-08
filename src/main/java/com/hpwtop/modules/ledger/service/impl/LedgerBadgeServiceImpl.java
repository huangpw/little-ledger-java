package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.mapper.LedgerBadgeMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerBadgeEntity;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeForm;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeQueryForm;
import com.hpwtop.modules.ledger.service.LedgerBadgeService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.UpdateEntity;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class LedgerBadgeServiceImpl implements LedgerBadgeService {
    private static final Set<String> CATEGORIES = Set.of(
        "record", "streak", "budget", "asset", "wish", "family", "ai");
    private static final Set<Integer> TIERS = Set.of(1, 2, 3, 4);
    private static final Set<String> PLATFORM_SCOPES = Set.of("all", "app", "web");
    private static final Set<Integer> STATUSES = Set.of(0, 1);

    private final LedgerBadgeMapper mapper;

    @Override
    @Transactional
    public Long add(Long operatorId, LedgerBadgeForm form) {
        requireUser(operatorId);
        if (form == null) {
            throw new HpwtopException("请求参数不能为空", 400);
        }

        LedgerBadgeEntity entity = validatedChanges(form, true);
        ensureUniqueCode(entity.getBadgeCode(), null);

        if (!StringUtils.hasText(entity.getCategory())) {
            entity.setCategory("record");
        }
        if (entity.getTier() == null) {
            entity.setTier(1);
        }
        if (entity.getDescription() == null) {
            entity.setDescription("");
        }
        if (entity.getTargetValue() == null) {
            entity.setTargetValue(BigDecimal.ONE);
        }
        if (!StringUtils.hasText(entity.getUnit())) {
            entity.setUnit("次");
        }
        if (!StringUtils.hasText(entity.getPlatformScope())) {
            entity.setPlatformScope("all");
        }
        if (entity.getIcon() == null) {
            entity.setIcon("");
        }
        if (!StringUtils.hasText(entity.getIconColor())) {
            entity.setIconColor("#006A42");
        }
        if (!StringUtils.hasText(entity.getIconBgColor())) {
            entity.setIconBgColor("#E6F5EE");
        }
        if (entity.getRewardText() == null) {
            entity.setRewardText("");
        }
        if (entity.getSortOrder() == null) {
            entity.setSortOrder(100);
        }
        if (entity.getIsSystem() == null) {
            entity.setIsSystem(false);
        }
        if (entity.getStatus() == null) {
            entity.setStatus(1);
        }
        if (entity.getRemark() == null) {
            entity.setRemark("");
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
    public void update(Long operatorId, LedgerBadgeForm form) {
        requireUser(operatorId);
        if (form == null || form.getId() == null || form.getId() <= 0) {
            throw new HpwtopException("徽章 ID 无效", 400);
        }

        LedgerBadgeEntity current = findActive(form.getId());
        LedgerBadgeEntity changes = validatedChanges(form, false);
        if (StringUtils.hasText(changes.getBadgeCode())
            && !changes.getBadgeCode().equals(current.getBadgeCode())) {
            ensureUniqueCode(changes.getBadgeCode(), current.getId());
        }

        changes.setId(null);
        changes.setUpdatedBy(operatorId);
        LedgerBadgeEntity patch = UpdateEntity.ofNotNull(changes);
        mapper.updateByQuery(patch, true, activeQuery().eq(LedgerBadgeEntity::getId, current.getId()));
    }

    @Override
    @Transactional
    public void delete(Long operatorId, List<Long> ids) {
        requireUser(operatorId);
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new HpwtopException("ids 必须包含有效的徽章 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        QueryWrapper targetQuery = activeQuery().in(LedgerBadgeEntity::getId, targetIds);
        List<LedgerBadgeEntity> targets = mapper.selectListByQuery(targetQuery);
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分徽章记录不存在", 404);
        }

        LedgerBadgeEntity changes = new LedgerBadgeEntity();
        changes.setIsDeleted(true);
        changes.setUpdatedBy(operatorId);
        mapper.updateByQuery(changes, true, targetQuery);
    }

    @Override
    public LedgerBadgeEntity info(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("徽章 ID 无效", 400);
        }
        return findActive(id);
    }

    @Override
    public List<LedgerBadgeEntity> list(Long operatorId, LedgerBadgeQueryForm form) {
        return mapper.selectListByQuery(listQuery(operatorId, form));
    }

    @Override
    public PageResult<LedgerBadgeEntity> page(Long operatorId, LedgerBadgeQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        Page<LedgerBadgeEntity> result = mapper.paginate(page, size, listQuery(operatorId, form));
        return PageResult.of(result);
    }

    @Override
    public Map<String, Object> summary(Long operatorId) {
        requireUser(operatorId);
        List<LedgerBadgeEntity> all = mapper.selectListByQuery(activeQuery());
        long enabledCount = all.stream().filter(item -> Integer.valueOf(1).equals(item.getStatus())).count();
        long systemCount = all.stream().filter(item -> Boolean.TRUE.equals(item.getIsSystem())).count();
        Map<String, Long> categoryCounts = new LinkedHashMap<>();
        for (LedgerBadgeEntity item : all) {
            String cat = StringUtils.hasText(item.getCategory()) ? item.getCategory() : "record";
            categoryCounts.merge(cat, 1L, Long::sum);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalCount", all.size());
        result.put("enabledCount", enabledCount);
        result.put("disabledCount", all.size() - enabledCount);
        result.put("systemCount", systemCount);
        result.put("categoryCounts", categoryCounts);
        return result;
    }

    private LedgerBadgeEntity findActive(Long id) {
        LedgerBadgeEntity entity = mapper.selectOneByQuery(activeQuery().eq(LedgerBadgeEntity::getId, id));
        if (entity == null) {
            throw new HpwtopException("徽章记录不存在", 404);
        }
        return entity;
    }

    private void ensureUniqueCode(String badgeCode, Long excludeId) {
        QueryWrapper query = activeQuery().eq(LedgerBadgeEntity::getBadgeCode, badgeCode);
        if (excludeId != null) {
            query.ne(LedgerBadgeEntity::getId, excludeId);
        }
        if (mapper.selectCountByQuery(query) > 0) {
            throw new HpwtopException("徽章编码已存在：" + badgeCode, 409);
        }
    }

    private QueryWrapper activeQuery() {
        return QueryWrapper.create().eq(LedgerBadgeEntity::getIsDeleted, false);
    }

    private QueryWrapper listQuery(Long operatorId, LedgerBadgeQueryForm form) {
        requireUser(operatorId);
        QueryWrapper query = activeQuery();
        if (form != null) {
            if (StringUtils.hasText(form.getCategory())) {
                String cat = form.getCategory().strip();
                validateCategory(cat);
                query.eq(LedgerBadgeEntity::getCategory, cat);
            }
            if (form.getTier() != null) {
                validateTier(form.getTier());
                query.eq(LedgerBadgeEntity::getTier, form.getTier());
            }
            if (StringUtils.hasText(form.getRuleCode())) {
                query.eq(LedgerBadgeEntity::getRuleCode, form.getRuleCode().strip());
            }
            if (StringUtils.hasText(form.getPlatformScope())) {
                String scope = form.getPlatformScope().strip();
                validatePlatformScope(scope);
                query.eq(LedgerBadgeEntity::getPlatformScope, scope);
            }
            if (form.getStatus() != null) {
                validateStatus(form.getStatus());
                query.eq(LedgerBadgeEntity::getStatus, form.getStatus());
            }
            query.eq(LedgerBadgeEntity::getIsSystem, form.getIsSystem(), form.getIsSystem() != null);

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                query.and(w -> {
                    w.like(LedgerBadgeEntity::getBadgeName, kw)
                        .or(LedgerBadgeEntity::getBadgeCode).like(kw)
                        .or(LedgerBadgeEntity::getDescription).like(kw)
                        .or(LedgerBadgeEntity::getRuleCode).like(kw)
                        .or(LedgerBadgeEntity::getRewardText).like(kw);
                });
            }
        }
        applyOrder(query, form);
        return query;
    }

    private void applyOrder(QueryWrapper query, LedgerBadgeQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "badgeCode" -> query.orderBy(LedgerBadgeEntity::getBadgeCode, asc);
                case "badgeName" -> query.orderBy(LedgerBadgeEntity::getBadgeName, asc);
                case "category" -> query.orderBy(LedgerBadgeEntity::getCategory, asc);
                case "tier" -> query.orderBy(LedgerBadgeEntity::getTier, asc);
                case "targetValue" -> query.orderBy(LedgerBadgeEntity::getTargetValue, asc);
                case "sortOrder" -> query.orderBy(LedgerBadgeEntity::getSortOrder, asc);
                case "status" -> query.orderBy(LedgerBadgeEntity::getStatus, asc);
                case "createdAt" -> query.orderBy(LedgerBadgeEntity::getCreatedAt, asc);
                case "updatedAt" -> query.orderBy(LedgerBadgeEntity::getUpdatedAt, asc);
                default -> query.orderBy(LedgerBadgeEntity::getSortOrder, true);
            }
            query.orderBy(LedgerBadgeEntity::getId, true);
            return;
        }
        query.orderBy(LedgerBadgeEntity::getSortOrder, true)
            .orderBy(LedgerBadgeEntity::getId, true);
    }

    private LedgerBadgeEntity validatedChanges(LedgerBadgeForm form, boolean creating) {
        LedgerBadgeEntity changes = new LedgerBadgeEntity();
        BeanUtils.copyProperties(form, changes);

        if (creating && !StringUtils.hasText(changes.getBadgeCode())) {
            throw new HpwtopException("徽章编码必填", 400);
        }
        if (changes.getBadgeCode() != null) {
            String code = changes.getBadgeCode().strip();
            if (code.isEmpty()) {
                throw new HpwtopException("徽章编码不能为空", 400);
            }
            validateLength(code, 64, "徽章编码");
            changes.setBadgeCode(code);
        }

        if (creating && !StringUtils.hasText(changes.getBadgeName())) {
            throw new HpwtopException("徽章名称必填", 400);
        }
        if (changes.getBadgeName() != null) {
            String name = changes.getBadgeName().strip();
            if (name.isEmpty()) {
                throw new HpwtopException("徽章名称不能为空", 400);
            }
            validateLength(name, 64, "徽章名称");
            changes.setBadgeName(name);
        }

        if (creating && !StringUtils.hasText(changes.getRuleCode())) {
            throw new HpwtopException("规则指标编码必填", 400);
        }
        if (changes.getRuleCode() != null) {
            String ruleCode = changes.getRuleCode().strip();
            if (ruleCode.isEmpty()) {
                throw new HpwtopException("规则指标编码不能为空", 400);
            }
            validateLength(ruleCode, 64, "规则指标编码");
            changes.setRuleCode(ruleCode);
        }

        if (changes.getCategory() != null) {
            String cat = changes.getCategory().strip();
            validateCategory(cat);
            changes.setCategory(cat);
        }
        if (changes.getTier() != null) {
            validateTier(changes.getTier());
        }
        if (changes.getPlatformScope() != null) {
            String scope = changes.getPlatformScope().strip();
            validatePlatformScope(scope);
            changes.setPlatformScope(scope);
        }
        if (changes.getStatus() != null) {
            validateStatus(changes.getStatus());
        }
        if (changes.getTargetValue() != null && changes.getTargetValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new HpwtopException("达成目标阈值必须大于 0", 400);
        }
        if (changes.getDescription() != null) {
            validateLength(changes.getDescription().strip(), 255, "获取规则说明");
            changes.setDescription(changes.getDescription().strip());
        }
        if (changes.getUnit() != null) {
            validateLength(changes.getUnit().strip(), 16, "单位");
            changes.setUnit(changes.getUnit().strip());
        }
        if (changes.getRewardText() != null) {
            validateLength(changes.getRewardText().strip(), 128, "权益说明");
            changes.setRewardText(changes.getRewardText().strip());
        }
        if (changes.getRemark() != null) {
            validateLength(changes.getRemark().strip(), 255, "备注");
            changes.setRemark(changes.getRemark().strip());
        }
        return changes;
    }

    private void requireUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new HpwtopException("未登录", 401);
        }
    }

    private void validateCategory(String category) {
        if (!CATEGORIES.contains(category)) {
            throw new HpwtopException("徽章分类无效", 400);
        }
    }

    private void validateTier(Integer tier) {
        if (!TIERS.contains(tier)) {
            throw new HpwtopException("徽章等级必须为 1-4", 400);
        }
    }

    private void validatePlatformScope(String scope) {
        if (!PLATFORM_SCOPES.contains(scope)) {
            throw new HpwtopException("适用端必须为 all、app 或 web", 400);
        }
    }

    private void validateStatus(Integer status) {
        if (!STATUSES.contains(status)) {
            throw new HpwtopException("状态必须为 0 或 1", 400);
        }
    }

    private void validateLength(String value, int maxLength, String label) {
        if (value != null && value.codePointCount(0, value.length()) > maxLength) {
            throw new HpwtopException(label + "不能超过 " + maxLength + " 个字符", 400);
        }
    }
}
