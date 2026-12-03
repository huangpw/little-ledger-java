package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.mapper.LedgerAccountTypeMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountTypeEntity;
import com.hpwtop.modules.ledger.model.form.LedgerAccountTypeForm;
import com.hpwtop.modules.ledger.model.form.LedgerAccountTypeQueryForm;
import com.hpwtop.modules.ledger.service.LedgerAccountTypeService;
import com.mybatisflex.core.query.QueryWrapper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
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
public class LedgerAccountTypeServiceImpl implements LedgerAccountTypeService {
    private static final long ROOT_ID = 0L;
    private static final int MAX_PATH_LENGTH = 500;
    private static final Set<String> ICON_TYPES = Set.of("font", "svg", "url");

    private final LedgerAccountTypeMapper mapper;

    @Override
    @Transactional
    public Long add(LedgerAccountTypeForm form, Long operatorId) {
        LedgerAccountTypeEntity entity = validatedChanges(form, true);
        mapper.lockForTreeWrite();
        validateUniqueTypeCode(entity.getTypeCode(), null);
        long parentId = entity.getParentId() == null ? ROOT_ID : entity.getParentId();
        setParent(entity, parentId, findParent(parentId));
        entity.setId(null);
        entity.setIsSystem(Boolean.TRUE.equals(form.getIsSystem()));
        entity.setIsPinned(Boolean.TRUE.equals(form.getIsPinned()));
        entity.setCreatedBy(operatorId);
        entity.setUpdatedBy(operatorId);
        mapper.insertSelective(entity);
        return entity.getId();
    }

    @Override
    @Transactional
    public void update(LedgerAccountTypeForm form, Long operatorId) {
        LedgerAccountTypeEntity changes = validatedChanges(form, false);
        mapper.lockForTreeWrite();
        LedgerAccountTypeEntity current = info(changes.getId());
        if (changes.getTypeCode() != null) {
            validateUniqueTypeCode(changes.getTypeCode(), current.getId());
        }
        changes.setUpdatedBy(operatorId);

        Long parentId = changes.getParentId();
        if (parentId != null && !parentId.equals(current.getParentId())) {
            move(current, changes, parentId, operatorId);
        }
        mapper.update(changes, true);
    }

    @Override
    @Transactional
    public void delete(List<Long> ids, Long operatorId) {
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= ROOT_ID)) {
            throw new HpwtopException("ids 必须包含有效的账户类型 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        mapper.lockForTreeWrite();
        List<LedgerAccountTypeEntity> targets = mapper.selectListByQuery(
            activeNodes().in(LedgerAccountTypeEntity::getId, targetIds));
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分账户类型不存在", 404);
        }
        if (targets.stream().anyMatch(LedgerAccountTypeEntity::getIsSystem)) {
            throw new HpwtopException("系统预设账户类型不能删除", 400);
        }
        long remainingChildren = mapper.selectCountByQuery(activeNodes()
            .in(LedgerAccountTypeEntity::getParentId, targetIds)
            .notIn(LedgerAccountTypeEntity::getId, targetIds));
        if (remainingChildren > 0) {
            throw new HpwtopException("请先删除或移走子类型，或一并提交删除", 400);
        }

        LedgerAccountTypeEntity changes = new LedgerAccountTypeEntity();
        changes.setIsDeleted(true);
        changes.setUpdatedBy(operatorId);
        mapper.updateByQuery(changes, true, activeNodes().in(LedgerAccountTypeEntity::getId, targetIds));
    }

    @Override
    public LedgerAccountTypeEntity info(Long id) {
        if (id == null || id <= ROOT_ID) {
            throw new HpwtopException("账户类型 ID 无效", 400);
        }
        LedgerAccountTypeEntity entity = mapper.selectOneByQuery(
            activeNodes().eq(LedgerAccountTypeEntity::getId, id));
        if (entity == null) {
            throw new HpwtopException("账户类型不存在", 404);
        }
        return entity;
    }

    @Override
    public List<LedgerAccountTypeEntity> list(LedgerAccountTypeQueryForm form) {
        return mapper.selectListByQuery(listQuery(form));
    }

    @Override
    public PageResult<LedgerAccountTypeEntity> page(LedgerAccountTypeQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        return PageResult.of(mapper.paginate(page, size, listQuery(form)));
    }

    @Override
    public List<LedgerAccountTypeEntity> tree() {
        return tree(null);
    }

    @Override
    public List<LedgerAccountTypeEntity> tree(LedgerAccountTypeQueryForm form) {
        List<LedgerAccountTypeEntity> nodes = list(form);
        Map<Long, LedgerAccountTypeEntity> byId = new HashMap<>();
        for (LedgerAccountTypeEntity node : nodes) {
            byId.put(node.getId(), node);
            node.setChildren(new ArrayList<>());
        }

        List<LedgerAccountTypeEntity> roots = new ArrayList<>();
        for (LedgerAccountTypeEntity node : nodes) {
            if (node.getParentId() == null || node.getParentId() == ROOT_ID) {
                roots.add(node);
            } else {
                LedgerAccountTypeEntity parent = byId.get(node.getParentId());
                if (parent != null) {
                    parent.getChildren().add(node);
                } else {
                    roots.add(node);
                }
            }
        }
        return roots;
    }

    private void move(LedgerAccountTypeEntity current, LedgerAccountTypeEntity changes,
        long parentId, Long operatorId) {
        LedgerAccountTypeEntity parent = findParent(parentId);
        String oldPath = current.getAncestors() + "," + current.getId();
        if (parent != null && (parent.getId().equals(current.getId())
            || (parent.getAncestors() + ",").startsWith(oldPath + ","))) {
            throw new HpwtopException("不能将账户类型移动到自身或其子类型下", 400);
        }

        setParent(changes, parentId, parent);
        String newPath = changes.getAncestors() + "," + current.getId();
        int pathGrowth = newPath.length() - oldPath.length();
        if (pathGrowth > 0 && mapper.selectLongestDescendantPath(oldPath) + pathGrowth > MAX_PATH_LENGTH) {
            throw new HpwtopException("移动后子类型的祖级路径过长", 400);
        }
        mapper.updateDescendantPaths(oldPath, newPath, changes.getLevel() - current.getLevel(), operatorId);
    }

    private LedgerAccountTypeEntity findParent(long parentId) {
        if (parentId == ROOT_ID) {
            return null;
        }
        LedgerAccountTypeEntity parent = mapper.selectOneByQuery(
            activeNodes().eq(LedgerAccountTypeEntity::getId, parentId));
        if (parent == null) {
            throw new HpwtopException("父级账户类型不存在", 400);
        }
        return parent;
    }

    private void setParent(LedgerAccountTypeEntity node, long parentId, LedgerAccountTypeEntity parent) {
        String ancestors = parent == null ? "0" : parent.getAncestors() + "," + parentId;
        if (ancestors.length() > MAX_PATH_LENGTH) {
            throw new HpwtopException("账户类型的祖级路径过长", 400);
        }
        node.setParentId(parentId);
        node.setAncestors(ancestors);
        node.setLevel(parent == null ? 1 : parent.getLevel() + 1);
    }

    private void validateUniqueTypeCode(String typeCode, Long excludeId) {
        QueryWrapper query = activeNodes().eq(LedgerAccountTypeEntity::getTypeCode, typeCode);
        if (excludeId != null) {
            query.ne(LedgerAccountTypeEntity::getId, excludeId);
        }
        if (mapper.selectCountByQuery(query) > 0) {
            throw new HpwtopException("类型编码已存在", 400);
        }
    }

    private QueryWrapper activeNodes() {
        return QueryWrapper.create().eq(LedgerAccountTypeEntity::getIsDeleted, false);
    }

    private QueryWrapper listQuery(LedgerAccountTypeQueryForm form) {
        QueryWrapper query = activeNodes();
        if (form != null) {
            validateParentId(form.getParentId());
            validateStatus(form.getStatus());
            validateAccountNature(form.getAccountNature());
            if (form.getLevel() != null && form.getLevel() < 1) {
                throw new HpwtopException("树层级必须大于等于 1", 400);
            }
            query.eq(LedgerAccountTypeEntity::getParentId, form.getParentId(), form.getParentId() != null)
                .eq(LedgerAccountTypeEntity::getStatus, form.getStatus(), form.getStatus() != null)
                .eq(LedgerAccountTypeEntity::getAccountNature, form.getAccountNature(), form.getAccountNature() != null)
                .eq(LedgerAccountTypeEntity::getIsCredit, form.getIsCredit(), form.getIsCredit() != null)
                .eq(LedgerAccountTypeEntity::getIsSelectable, form.getIsSelectable(), form.getIsSelectable() != null)
                .eq(LedgerAccountTypeEntity::getLevel, form.getLevel(), form.getLevel() != null);

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                query.and(w -> {
                    w.like(LedgerAccountTypeEntity::getTypeName, kw)
                        .or(LedgerAccountTypeEntity::getTypeCode).like(kw)
                        .or(LedgerAccountTypeEntity::getSubtitle).like(kw)
                        .or(LedgerAccountTypeEntity::getRemark).like(kw);
                });
            }
        }
        applyOrder(query, form);
        return query;
    }

    private void applyOrder(QueryWrapper query, LedgerAccountTypeQueryForm form) {
        query.orderBy(LedgerAccountTypeEntity::getIsPinned, false);
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "sortOrder" -> query.orderBy(LedgerAccountTypeEntity::getSortOrder, asc);
                case "level" -> query.orderBy(LedgerAccountTypeEntity::getLevel, asc);
                case "status" -> query.orderBy(LedgerAccountTypeEntity::getStatus, asc);
                case "createdAt" -> query.orderBy(LedgerAccountTypeEntity::getCreatedAt, asc);
                case "updatedAt" -> query.orderBy(LedgerAccountTypeEntity::getUpdatedAt, asc);
                case "id" -> query.orderBy(LedgerAccountTypeEntity::getId, asc);
                default -> {
                    query.orderBy(LedgerAccountTypeEntity::getParentId, true)
                        .orderBy(LedgerAccountTypeEntity::getSortOrder, true);
                }
            }
            query.orderBy(LedgerAccountTypeEntity::getId, true);
            return;
        }
        query.orderBy(LedgerAccountTypeEntity::getParentId, true)
            .orderBy(LedgerAccountTypeEntity::getSortOrder, true)
            .orderBy(LedgerAccountTypeEntity::getId, true);
    }

    private LedgerAccountTypeEntity validatedChanges(LedgerAccountTypeForm form, boolean creating) {
        LedgerAccountTypeEntity changes = new LedgerAccountTypeEntity();
        BeanUtils.copyProperties(form, changes);
        validateParentId(changes.getParentId());
        validateStatus(changes.getStatus());
        validateAccountNature(changes.getAccountNature());
        changes.setTypeCode(validateName(changes.getTypeCode(), 64, "类型编码", creating));
        changes.setTypeName(validateName(changes.getTypeName(), 64, "类型名称", creating));
        validateLength(changes.getSubtitle(), 100, "副标题");
        validateLength(changes.getIcon(), 128, "图标");
        validateLength(changes.getIconColor(), 32, "图标前景色");
        validateLength(changes.getIconBgColor(), 32, "图标背景色");
        validateLength(changes.getRemark(), 255, "备注");
        if (changes.getIconType() != null) {
            if (!StringUtils.hasText(changes.getIconType())) {
                changes.setIconType(null);
            } else if (!ICON_TYPES.contains(changes.getIconType())) {
                throw new HpwtopException("图标类型必须为 font、svg 或 url", 400);
            }
        }
        return changes;
    }

    private String validateName(String value, int maxLength, String label, boolean required) {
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

    private void validateAccountNature(Integer nature) {
        if (nature != null && (nature < 1 || nature > 3)) {
            throw new HpwtopException("账户性质必须为 1、2 或 3", 400);
        }
    }

    private void validateParentId(Long parentId) {
        if (parentId != null && parentId < ROOT_ID) {
            throw new HpwtopException("父级账户类型 ID 无效", 400);
        }
    }
}
