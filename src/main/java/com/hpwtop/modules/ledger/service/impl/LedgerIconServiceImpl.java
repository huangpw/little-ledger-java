package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.mapper.LedgerIconMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerIconEntity;
import com.hpwtop.modules.ledger.model.form.LedgerIconForm;
import com.hpwtop.modules.ledger.model.form.LedgerIconQueryForm;
import com.hpwtop.modules.ledger.service.LedgerIconService;
import com.mybatisflex.core.query.QueryWrapper;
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
public class LedgerIconServiceImpl implements LedgerIconService {
    private static final String DEFAULT_SCENE = "expense";
    private static final String DEFAULT_GROUP_NAME = "其他";
    private static final String DEFAULT_ICON_TYPE = "font";
    private static final Set<String> SCENES = Set.of("expense", "income", "account", "common");
    private static final Set<String> ICON_TYPES = Set.of("font", "svg", "url");

    private final LedgerIconMapper mapper;

    @Override
    @Transactional
    public Long add(LedgerIconForm form) {
        if (form == null) {
            throw new HpwtopException("请求参数不能为空", 400);
        }
        LedgerIconEntity entity = validatedChanges(form, true);
        if (entity.getScene() == null) {
            entity.setScene(DEFAULT_SCENE);
        }
        if (entity.getGroupName() == null) {
            entity.setGroupName(DEFAULT_GROUP_NAME);
        }
        if (entity.getIconType() == null) {
            entity.setIconType(DEFAULT_ICON_TYPE);
        }
        validateUniqueSceneCode(entity.getScene(), entity.getIconCode(), null);
        entity.setId(null);
        mapper.insertSelective(entity);
        return entity.getId();
    }

    @Override
    @Transactional
    public void update(LedgerIconForm form) {
        if (form == null || form.getId() == null || form.getId() <= 0) {
            throw new HpwtopException("图标 ID 无效", 400);
        }
        LedgerIconEntity changes = validatedChanges(form, false);
        LedgerIconEntity current = info(changes.getId());
        String targetScene = changes.getScene() != null ? changes.getScene() : current.getScene();
        String targetIconCode = changes.getIconCode() != null ? changes.getIconCode() : current.getIconCode();
        if (changes.getScene() != null || changes.getIconCode() != null) {
            validateUniqueSceneCode(targetScene, targetIconCode, current.getId());
        }
        mapper.update(changes, true);
    }

    @Override
    @Transactional
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new HpwtopException("ids 必须包含有效的图标 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        List<LedgerIconEntity> targets = mapper.selectListByQuery(
            activeRows().in(LedgerIconEntity::getId, targetIds));
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分图标不存在", 404);
        }

        LedgerIconEntity changes = new LedgerIconEntity();
        changes.setIsDeleted(true);
        mapper.updateByQuery(changes, true, activeRows().in(LedgerIconEntity::getId, targetIds));
    }

    @Override
    public LedgerIconEntity info(Long id) {
        if (id == null || id <= 0) {
            throw new HpwtopException("图标 ID 无效", 400);
        }
        LedgerIconEntity entity = mapper.selectOneByQuery(
            activeRows().eq(LedgerIconEntity::getId, id));
        if (entity == null) {
            throw new HpwtopException("图标不存在", 404);
        }
        return entity;
    }

    @Override
    public List<LedgerIconEntity> list(LedgerIconQueryForm form) {
        return mapper.selectListByQuery(listQuery(form));
    }

    @Override
    public PageResult<LedgerIconEntity> page(LedgerIconQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        return PageResult.of(mapper.paginate(page, size, listQuery(form)));
    }

    @Override
    public List<String> groups(String scene, Integer status) {
        String normalizedScene = normalizeOptionalScene(scene);
        validateStatus(status);
        return mapper.selectDistinctGroups(normalizedScene, status);
    }

    private void validateUniqueSceneCode(String scene, String iconCode, Long excludeId) {
        QueryWrapper query = activeRows()
            .eq(LedgerIconEntity::getScene, scene)
            .eq(LedgerIconEntity::getIconCode, iconCode);
        if (excludeId != null) {
            query.ne(LedgerIconEntity::getId, excludeId);
        }
        if (mapper.selectCountByQuery(query) > 0) {
            throw new HpwtopException("该场景下图标标识已存在", 400);
        }
    }

    private QueryWrapper activeRows() {
        return QueryWrapper.create().eq(LedgerIconEntity::getIsDeleted, false);
    }

    private QueryWrapper listQuery(LedgerIconQueryForm form) {
        QueryWrapper query = activeRows();
        if (form != null) {
            String scene = normalizeOptionalScene(form.getScene());
            String iconType = normalizeOptionalIconType(form.getIconType());
            validateStatus(form.getStatus());

            query.eq(LedgerIconEntity::getScene, scene, scene != null)
                .eq(LedgerIconEntity::getGroupName,
                    StringUtils.hasText(form.getGroupName()) ? form.getGroupName().strip() : null,
                    StringUtils.hasText(form.getGroupName()))
                .eq(LedgerIconEntity::getIconType, iconType, iconType != null)
                .eq(LedgerIconEntity::getStatus, form.getStatus(), form.getStatus() != null);

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                query.and(w -> {
                    w.like(LedgerIconEntity::getIconName, kw)
                        .or(LedgerIconEntity::getIconCode).like(kw)
                        .or(LedgerIconEntity::getGroupName).like(kw);
                });
            }
        }
        applyOrder(query, form);
        return query;
    }

    private void applyOrder(QueryWrapper query, LedgerIconQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "sortOrder" -> query.orderBy(LedgerIconEntity::getSortOrder, asc);
                case "scene" -> query.orderBy(LedgerIconEntity::getScene, asc);
                case "groupName" -> query.orderBy(LedgerIconEntity::getGroupName, asc);
                case "iconName" -> query.orderBy(LedgerIconEntity::getIconName, asc);
                case "status" -> query.orderBy(LedgerIconEntity::getStatus, asc);
                case "createdAt" -> query.orderBy(LedgerIconEntity::getCreatedAt, asc);
                case "updatedAt" -> query.orderBy(LedgerIconEntity::getUpdatedAt, asc);
                case "id" -> query.orderBy(LedgerIconEntity::getId, asc);
                default -> query.orderBy(LedgerIconEntity::getSortOrder, false);
            }
            query.orderBy(LedgerIconEntity::getId, false);
            return;
        }
        query.orderBy(LedgerIconEntity::getSortOrder, false)
            .orderBy(LedgerIconEntity::getId, false);
    }

    private LedgerIconEntity validatedChanges(LedgerIconForm form, boolean creating) {
        LedgerIconEntity changes = new LedgerIconEntity();
        BeanUtils.copyProperties(form, changes);
        changes.setScene(normalizeOptionalScene(changes.getScene()));
        changes.setIconType(normalizeOptionalIconType(changes.getIconType()));
        if (changes.getGroupName() != null) {
            if (!StringUtils.hasText(changes.getGroupName())) {
                if (creating) {
                    changes.setGroupName(null);
                } else {
                    throw new HpwtopException("筛选分组标签不能为空", 400);
                }
            } else {
                String normalized = changes.getGroupName().strip();
                validateLength(normalized, 32, "筛选分组标签");
                changes.setGroupName(normalized);
            }
        }
        changes.setIconName(validateRequiredText(changes.getIconName(), 64, "图标名称", creating));
        changes.setIconCode(validateRequiredText(changes.getIconCode(), 128, "图标标识", creating));
        validateStatus(changes.getStatus());
        return changes;
    }

    private String normalizeOptionalScene(String scene) {
        if (scene == null || !StringUtils.hasText(scene)) {
            return null;
        }
        String normalized = scene.strip();
        if (!SCENES.contains(normalized)) {
            throw new HpwtopException("适用场景必须为 expense、income、account 或 common", 400);
        }
        return normalized;
    }

    private String normalizeOptionalIconType(String iconType) {
        if (iconType == null || !StringUtils.hasText(iconType)) {
            return null;
        }
        String normalized = iconType.strip();
        if (!ICON_TYPES.contains(normalized)) {
            throw new HpwtopException("图标类型必须为 font、svg 或 url", 400);
        }
        return normalized;
    }

    private String validateRequiredText(String value, int maxLength, String label, boolean required) {
        if ((required || value != null) && !StringUtils.hasText(value)) {
            throw new HpwtopException(label + "不能为空", 400);
        }
        String normalized = value == null ? null : value.strip();
        validateLength(normalized, maxLength, label);
        return normalized;
    }

    private void validateLength(String value, int maxLength, String label) {
        if (value != null && value.codePointCount(0, value.length()) > maxLength) {
            throw new HpwtopException(label + "不能超过 " + maxLength + " 个字符", 400);
        }
    }

    private void validateStatus(Integer status) {
        if (status != null && status != 0 && status != 1) {
            throw new HpwtopException("状态必须为 0 或 1", 400);
        }
    }
}
