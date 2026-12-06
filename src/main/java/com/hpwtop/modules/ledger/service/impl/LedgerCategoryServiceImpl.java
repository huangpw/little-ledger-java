package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.base.entity.sys.BaseSysUserEntity;
import com.hpwtop.modules.base.mapper.sys.BaseSysUserMapper;
import com.hpwtop.modules.ledger.mapper.LedgerCategoryMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerCategoryEntity;
import com.hpwtop.modules.user.entity.UserInfoEntity;
import com.hpwtop.modules.user.mapper.UserInfoMapper;
import com.hpwtop.modules.ledger.model.form.LedgerCategoryForm;
import com.hpwtop.modules.ledger.model.form.LedgerCategoryQueryForm;
import com.hpwtop.modules.ledger.service.LedgerCategoryService;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.UpdateEntity;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class LedgerCategoryServiceImpl implements LedgerCategoryService {
    private static final long ROOT_ID = 0L;
    private static final long SYSTEM_USER_ID = 0L;
    private static final long GLOBAL_LEDGER_ID = 0L;
    private static final int MAX_PATH_LENGTH = 500;
    private static final int DIRECTION_EXPENSE = 1;
    private static final int DIRECTION_INCOME = 2;
    private static final BigDecimal MAX_BUDGET = new BigDecimal("999999999999.99");
    private static final Set<String> ICON_TYPES = Set.of("font", "svg", "url");

    private final LedgerCategoryMapper mapper;
    private final BaseSysUserMapper sysUserMapper;
    private final UserInfoMapper userInfoMapper;
    private final DataScopeHelper dataScopeHelper;
    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public Long add(Long operatorId, LedgerCategoryForm form) {
        requireUser(operatorId);
        LedgerCategoryEntity entity = validatedChanges(form, true);
        boolean admin = isAdminUser();
        boolean allScope = admin && dataScopeHelper.isAllDataScope();
        if (Boolean.TRUE.equals(form.getIsSystem()) && !allScope) {
            throw new HpwtopException("无权设置系统预设收支分类", 403);
        }
        long ownerUserId = admin
            ? (form.getUserId() == null ? (allScope ? SYSTEM_USER_ID : operatorId) : form.getUserId())
            : operatorId;
        if (ownerUserId < SYSTEM_USER_ID) {
            throw new HpwtopException("用户 ID 无效", 400);
        }
        if (ownerUserId == SYSTEM_USER_ID) {
            if (!allScope) {
                throw new HpwtopException("无权创建系统级收支分类", 403);
            }
        } else {
            dataScopeHelper.assertCanAccessUser(operatorId, ownerUserId);
        }
        long ledgerId = entity.getLedgerId() == null ? GLOBAL_LEDGER_ID : entity.getLedgerId();

        mapper.lockForTreeWrite();
        long parentId = entity.getParentId() == null ? ROOT_ID : entity.getParentId();
        LedgerCategoryEntity parent = findParent(parentId, operatorId, admin, ownerUserId, ledgerId);
        if (entity.getDirection() == null) {
            if (parent != null) {
                entity.setDirection(parent.getDirection());
            } else {
                throw new HpwtopException("收支方向不能为空", 400);
            }
        } else if (parent != null && !parent.getDirection().equals(entity.getDirection())) {
            throw new HpwtopException("子分类的收支方向必须与父级一致", 400);
        }

        setParent(entity, parentId, parent);
        if (entity.getNodeType() == null) {
            entity.setNodeType(Math.min(entity.getLevel(), 3));
        }
        if (StringUtils.hasText(entity.getCategoryCode())) {
            validateUniqueCategoryCode(ownerUserId, ledgerId, entity.getCategoryCode(), null);
        }
        if (entity.getDirection() == DIRECTION_INCOME) {
            entity.setMonthlyBudget(null);
            entity.setOverBudgetAlert(false);
        }

        entity.setId(null);
        entity.setUserId(ownerUserId);
        entity.setLedgerId(ledgerId);
        entity.setIsSystem(Boolean.TRUE.equals(form.getIsSystem()));
        entity.setCreatedBy(operatorId);
        entity.setUpdatedBy(operatorId);
        mapper.insertSelective(entity);
        return entity.getId();
    }

    @Override
    @Transactional
    public void update(Long operatorId, LedgerCategoryForm form) {
        requireUser(operatorId);
        LedgerCategoryEntity changes = validatedChanges(form, false);
        boolean admin = isAdminUser();

        mapper.lockForTreeWrite();
        LedgerCategoryEntity current = findCategoryForWrite(changes.getId(), operatorId, admin);
        if (changes.getIsSystem() != null && !changes.getIsSystem().equals(current.getIsSystem())
            && (!admin || !dataScopeHelper.isAllDataScope())) {
            throw new HpwtopException("无权设置系统预设收支分类", 403);
        }
        Integer effectiveDirection = changes.getDirection() != null ? changes.getDirection() : current.getDirection();
        if (changes.getDirection() != null && !changes.getDirection().equals(current.getDirection())) {
            long childCount = mapper.selectCountByQuery(
                activeNodes().eq(LedgerCategoryEntity::getParentId, current.getId()));
            if (childCount > 0) {
                throw new HpwtopException("存在子分类时不能修改收支方向", 400);
            }
        }

        Long parentId = changes.getParentId();
        long effectiveLedgerId = changes.getLedgerId() != null ? changes.getLedgerId() : current.getLedgerId();
        if (parentId != null && !parentId.equals(current.getParentId())) {
            move(current, changes, parentId, effectiveDirection, operatorId, admin, current.getUserId(), effectiveLedgerId);
        } else if (current.getParentId() != null && current.getParentId() != ROOT_ID
            && changes.getDirection() != null && !changes.getDirection().equals(current.getDirection())) {
            LedgerCategoryEntity parent = findParent(current.getParentId(), operatorId, admin, current.getUserId(), effectiveLedgerId);
            if (parent != null && !parent.getDirection().equals(effectiveDirection)) {
                throw new HpwtopException("子分类的收支方向必须与父级一致", 400);
            }
        }

        String effectiveCode = changes.getCategoryCode() != null ? changes.getCategoryCode() : current.getCategoryCode();
        if (StringUtils.hasText(effectiveCode)) {
            validateUniqueCategoryCode(current.getUserId(), effectiveLedgerId, effectiveCode, current.getId());
        }

        boolean clearBudget = effectiveDirection == DIRECTION_INCOME
            || (form.isMonthlyBudgetProvided() && changes.getMonthlyBudget() == null);
        if (effectiveDirection == DIRECTION_INCOME) {
            changes.setMonthlyBudget(null);
            changes.setOverBudgetAlert(false);
        }

        changes.setUserId(null);
        changes.setUpdatedBy(operatorId);
        LedgerCategoryEntity patch = UpdateEntity.ofNotNull(changes);
        if (clearBudget) {
            patch.setMonthlyBudget(null);
        }
        mapper.updateByQuery(patch, true, activeNodes().eq(LedgerCategoryEntity::getId, current.getId()));
    }

    @Override
    @Transactional
    public void delete(Long operatorId, List<Long> ids) {
        requireUser(operatorId);
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= ROOT_ID)) {
            throw new HpwtopException("ids 必须包含有效的收支分类 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        boolean admin = isAdminUser();
        mapper.lockForTreeWrite();

        QueryWrapper targetQuery = activeNodes().in(LedgerCategoryEntity::getId, targetIds);
        dataScopeHelper.applyUserScope(targetQuery, operatorId, LedgerCategoryEntity::getUserId, LedgerCategoryEntity::getId);
        List<LedgerCategoryEntity> targets = mapper.selectListByQuery(targetQuery);
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分收支分类不存在或无权删除", 404);
        }
        if (targets.stream().anyMatch(item -> Boolean.TRUE.equals(item.getIsSystem()))) {
            throw new HpwtopException("系统预设收支分类不能删除", 400);
        }

        long remainingChildren = mapper.selectCountByQuery(activeNodes()
            .in(LedgerCategoryEntity::getParentId, targetIds)
            .notIn(LedgerCategoryEntity::getId, targetIds));
        if (remainingChildren > 0) {
            throw new HpwtopException("请先删除或移走子分类，或一并提交删除", 400);
        }

        LedgerCategoryEntity changes = new LedgerCategoryEntity();
        changes.setIsDeleted(true);
        changes.setUpdatedBy(operatorId);
        mapper.updateByQuery(changes, true, activeNodes().in(LedgerCategoryEntity::getId, targetIds));
    }

    @Override
    public LedgerCategoryEntity info(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= ROOT_ID) {
            throw new HpwtopException("收支分类 ID 无效", 400);
        }
        QueryWrapper query = readableNodes(operatorId, isAdminUser())
            .eq(LedgerCategoryEntity::getId, id);
        LedgerCategoryEntity entity = mapper.selectOneByQuery(query);
        if (entity == null) {
            throw new HpwtopException("收支分类不存在", 404);
        }
        populateUserNames(List.of(entity));
        return entity;
    }

    @Override
    public List<LedgerCategoryEntity> list(Long operatorId, LedgerCategoryQueryForm form) {
        List<LedgerCategoryEntity> records = mapper.selectListByQuery(listQuery(operatorId, form));
        populateUserNames(records);
        return records;
    }

    @Override
    public PageResult<LedgerCategoryEntity> page(Long operatorId, LedgerCategoryQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        var result = mapper.paginate(page, size, listQuery(operatorId, form));
        populateUserNames(result.getRecords());
        return PageResult.of(result);
    }

    private void populateUserNames(List<LedgerCategoryEntity> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        Set<Long> userIds = new HashSet<>();
        Set<Long> ledgerIds = new HashSet<>();
        for (LedgerCategoryEntity item : list) {
            if (item.getUserId() != null && item.getUserId() > SYSTEM_USER_ID) {
                userIds.add(item.getUserId());
            }
            if (item.getLedgerId() != null && item.getLedgerId() > GLOBAL_LEDGER_ID) {
                ledgerIds.add(item.getLedgerId());
            }
        }
        Map<Long, String> userNameMap = resolveUserNames(userIds);
        Map<Long, String> ledgerShortNameMap = LedgerBookLookup.resolveShortNames(jdbcTemplate, ledgerIds);
        for (LedgerCategoryEntity item : list) {
            Long uid = item.getUserId();
            if (uid == null || uid == SYSTEM_USER_ID) {
                item.setUserName("系统预设");
            } else {
                item.setUserName(userNameMap.get(uid));
            }
            Long lid = item.getLedgerId();
            if (lid == null || lid == GLOBAL_LEDGER_ID) {
                item.setLedgerShortName("系统预设");
            } else {
                item.setLedgerShortName(ledgerShortNameMap.get(lid));
            }
        }
    }

    private Map<Long, String> resolveUserNames(Set<Long> userIds) {
        Map<Long, String> result = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return result;
        }
        for (BaseSysUserEntity user : sysUserMapper.selectListByIds(userIds)) {
            String displayName = firstNonBlank(user.getName(), user.getNickName(), user.getUsername());
            if (displayName != null) {
                result.put(user.getId(), displayName);
            }
        }
        Set<Long> remaining = new HashSet<>(userIds);
        remaining.removeAll(result.keySet());
        if (!remaining.isEmpty()) {
            for (UserInfoEntity appUser : userInfoMapper.selectListByIds(remaining)) {
                String displayName = firstNonBlank(appUser.getNickName(), appUser.getPhone());
                if (displayName != null) {
                    result.put(appUser.getId(), displayName);
                }
            }
        }
        return result;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.strip();
            }
        }
        return null;
    }

    @Override
    public List<LedgerCategoryEntity> tree(Long operatorId) {
        return tree(operatorId, null);
    }

    @Override
    public List<LedgerCategoryEntity> tree(Long operatorId, LedgerCategoryQueryForm form) {
        List<LedgerCategoryEntity> nodes = list(operatorId, form);
        Map<Long, LedgerCategoryEntity> byId = new HashMap<>();
        for (LedgerCategoryEntity node : nodes) {
            byId.put(node.getId(), node);
            node.setChildren(new ArrayList<>());
        }

        List<LedgerCategoryEntity> roots = new ArrayList<>();
        for (LedgerCategoryEntity node : nodes) {
            if (node.getParentId() == null || node.getParentId() == ROOT_ID) {
                roots.add(node);
            } else {
                LedgerCategoryEntity parent = byId.get(node.getParentId());
                if (parent != null) {
                    parent.getChildren().add(node);
                } else {
                    roots.add(node);
                }
            }
        }
        return roots;
    }

    private void move(LedgerCategoryEntity current, LedgerCategoryEntity changes,
        long parentId, Integer effectiveDirection, Long operatorId, boolean admin,
        Long ownerUserId, Long ownerLedgerId) {
        LedgerCategoryEntity parent = findParent(parentId, operatorId, admin, ownerUserId, ownerLedgerId);
        if (parent != null && !parent.getDirection().equals(effectiveDirection)) {
            throw new HpwtopException("不能移动到不同收支方向的父级分类下", 400);
        }

        String oldPath = current.getAncestors() + "," + current.getId();
        if (parent != null && (parent.getId().equals(current.getId())
            || (parent.getAncestors() + ",").startsWith(oldPath + ","))) {
            throw new HpwtopException("不能将分类移动到自身或其子分类下", 400);
        }

        setParent(changes, parentId, parent);
        String newPath = changes.getAncestors() + "," + current.getId();
        int pathGrowth = newPath.length() - oldPath.length();
        if (pathGrowth > 0 && mapper.selectLongestDescendantPath(oldPath) + pathGrowth > MAX_PATH_LENGTH) {
            throw new HpwtopException("移动后子分类的祖级路径过长", 400);
        }
        mapper.updateDescendantPaths(oldPath, newPath, changes.getLevel() - current.getLevel(), operatorId);
    }

    private LedgerCategoryEntity findParent(long parentId, Long operatorId, boolean admin,
        Long ownerUserId, Long ownerLedgerId) {
        if (parentId == ROOT_ID) {
            return null;
        }
        LedgerCategoryEntity parent = mapper.selectOneByQuery(
            readableNodes(operatorId, admin).eq(LedgerCategoryEntity::getId, parentId));
        if (parent == null) {
            throw new HpwtopException("父级收支分类不存在", 400);
        }
        if (ownerLedgerId != null && parent.getLedgerId() != null && !ownerLedgerId.equals(parent.getLedgerId())) {
            throw new HpwtopException("不能跨账本挂载父级分类", 400);
        }
        if (ownerUserId != null && parent.getUserId() != null && !ownerUserId.equals(parent.getUserId())) {
            throw new HpwtopException("不能跨用户挂载父级分类", 400);
        }
        return parent;
    }

    private LedgerCategoryEntity findCategoryForWrite(Long id, Long operatorId, boolean admin) {
        if (id == null || id <= ROOT_ID) {
            throw new HpwtopException("收支分类 ID 无效", 400);
        }
        QueryWrapper query = activeNodes().eq(LedgerCategoryEntity::getId, id);
        dataScopeHelper.applyUserScope(query, operatorId, LedgerCategoryEntity::getUserId, LedgerCategoryEntity::getId);
        LedgerCategoryEntity entity = mapper.selectOneByQuery(query);
        if (entity == null) {
            throw new HpwtopException("收支分类不存在或无权修改", 404);
        }
        if ((!admin || !dataScopeHelper.isAllDataScope()) && Boolean.TRUE.equals(entity.getIsSystem())) {
            throw new HpwtopException("无权修改系统预设收支分类", 403);
        }
        return entity;
    }

    private void setParent(LedgerCategoryEntity node, long parentId, LedgerCategoryEntity parent) {
        String ancestors = parent == null ? "0" : parent.getAncestors() + "," + parentId;
        if (ancestors.length() > MAX_PATH_LENGTH) {
            throw new HpwtopException("收支分类的祖级路径过长", 400);
        }
        node.setParentId(parentId);
        node.setAncestors(ancestors);
        node.setLevel(parent == null ? 1 : parent.getLevel() + 1);
    }

    private void validateUniqueCategoryCode(Long userId, Long ledgerId, String categoryCode, Long excludeId) {
        QueryWrapper query = activeNodes()
            .eq(LedgerCategoryEntity::getUserId, userId)
            .eq(LedgerCategoryEntity::getLedgerId, ledgerId)
            .eq(LedgerCategoryEntity::getCategoryCode, categoryCode);
        if (excludeId != null) {
            query.ne(LedgerCategoryEntity::getId, excludeId);
        }
        if (mapper.selectCountByQuery(query) > 0) {
            throw new HpwtopException("分类编码已存在", 400);
        }
    }

    private boolean isAdminUser() {
        return HpwtopSecurityUtil.getCurrentUserType() == UserTypeEnum.ADMIN;
    }

    private void requireUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new HpwtopException("未登录", 401);
        }
    }

    private QueryWrapper activeNodes() {
        return QueryWrapper.create().eq(LedgerCategoryEntity::getIsDeleted, false);
    }

    private QueryWrapper readableNodes(Long operatorId, boolean admin) {
        QueryWrapper query = activeNodes();
        if (dataScopeHelper.isAllDataScope()) {
            return query;
        }
        QueryWrapper ownCheck = activeNodes();
        dataScopeHelper.applyUserScope(ownCheck, operatorId, LedgerCategoryEntity::getUserId, LedgerCategoryEntity::getId);
        if (mapper.selectCountByQuery(ownCheck) > 0) {
            dataScopeHelper.applyUserScope(query, operatorId, LedgerCategoryEntity::getUserId, LedgerCategoryEntity::getId);
        } else {
            dataScopeHelper.applyUserScopeIncludingSystem(query, operatorId, LedgerCategoryEntity::getUserId, SYSTEM_USER_ID);
        }
        return query;
    }

    private QueryWrapper listQuery(Long operatorId, LedgerCategoryQueryForm form) {
        requireUser(operatorId);
        boolean admin = isAdminUser();
        boolean allScope = admin && dataScopeHelper.isAllDataScope();
        QueryWrapper query = readableNodes(operatorId, admin);
        if (form != null) {
            if (admin && form.getUserId() != null) {
                if (form.getUserId() < SYSTEM_USER_ID) {
                    throw new HpwtopException("用户 ID 无效", 400);
                }
                query.eq(LedgerCategoryEntity::getUserId, form.getUserId());
            }
            validateLedgerId(form.getLedgerId());
            validateParentId(form.getParentId());
            validateDirection(form.getDirection());
            validateNodeType(form.getNodeType());
            validateStatus(form.getStatus());
            if (form.getLevel() != null && form.getLevel() < 1) {
                throw new HpwtopException("树层级必须大于等于 1", 400);
            }
            if (form.getLedgerId() != null) {
                // 精确按账本 ID 查询，避免将系统预设树(ledger_id=0)与用户账本树重复混排
                query.eq(LedgerCategoryEntity::getLedgerId, form.getLedgerId());
            } else if (allScope && form.getUserId() == null) {
                // 全权限管理员未显式指定账本或用户时，默认仅展示系统预设分类树，避免把所有用户账本副本混入同一棵树
                query.eq(LedgerCategoryEntity::getUserId, SYSTEM_USER_ID)
                    .eq(LedgerCategoryEntity::getLedgerId, GLOBAL_LEDGER_ID);
            }
            query.eq(LedgerCategoryEntity::getParentId, form.getParentId(), form.getParentId() != null)
                .eq(LedgerCategoryEntity::getDirection, form.getDirection(), form.getDirection() != null)
                .eq(LedgerCategoryEntity::getNodeType, form.getNodeType(), form.getNodeType() != null)
                .eq(LedgerCategoryEntity::getLevel, form.getLevel(), form.getLevel() != null)
                .eq(LedgerCategoryEntity::getIsSelectable, form.getIsSelectable(), form.getIsSelectable() != null)
                .eq(LedgerCategoryEntity::getIsPinned, form.getIsPinned(), form.getIsPinned() != null)
                .eq(LedgerCategoryEntity::getIsFixed, form.getIsFixed(), form.getIsFixed() != null)
                .eq(LedgerCategoryEntity::getIncludeInTotal, form.getIncludeInTotal(), form.getIncludeInTotal() != null)
                .eq(LedgerCategoryEntity::getStatus, form.getStatus(), form.getStatus() != null);

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                query.and(w -> {
                    w.like(LedgerCategoryEntity::getCategoryName, kw)
                        .or(LedgerCategoryEntity::getCategoryCode).like(kw)
                        .or(LedgerCategoryEntity::getBadgeText).like(kw)
                        .or(LedgerCategoryEntity::getKeywords).like(kw)
                        .or(LedgerCategoryEntity::getRemark).like(kw);
                });
            }
        } else if (allScope) {
            query.eq(LedgerCategoryEntity::getUserId, SYSTEM_USER_ID)
                .eq(LedgerCategoryEntity::getLedgerId, GLOBAL_LEDGER_ID);
        }
        applyOrder(query, form);
        return query;
    }

    private void applyOrder(QueryWrapper query, LedgerCategoryQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "sortOrder" -> query.orderBy(LedgerCategoryEntity::getSortOrder, asc);
                case "level" -> query.orderBy(LedgerCategoryEntity::getLevel, asc);
                case "direction" -> query.orderBy(LedgerCategoryEntity::getDirection, asc);
                case "monthlyBudget" -> query.orderBy(LedgerCategoryEntity::getMonthlyBudget, asc);
                case "status" -> query.orderBy(LedgerCategoryEntity::getStatus, asc);
                case "createdAt" -> query.orderBy(LedgerCategoryEntity::getCreatedAt, asc);
                case "updatedAt" -> query.orderBy(LedgerCategoryEntity::getUpdatedAt, asc);
                case "id" -> query.orderBy(LedgerCategoryEntity::getId, asc);
                default -> query.orderBy(LedgerCategoryEntity::getDirection, true)
                    .orderBy(LedgerCategoryEntity::getParentId, true)
                    .orderBy(LedgerCategoryEntity::getSortOrder, true);
            }
            query.orderBy(LedgerCategoryEntity::getId, true);
            return;
        }
        query.orderBy(LedgerCategoryEntity::getDirection, true)
            .orderBy(LedgerCategoryEntity::getParentId, true)
            .orderBy(LedgerCategoryEntity::getSortOrder, true)
            .orderBy(LedgerCategoryEntity::getId, true);
    }

    private LedgerCategoryEntity validatedChanges(LedgerCategoryForm form, boolean creating) {
        LedgerCategoryEntity changes = new LedgerCategoryEntity();
        BeanUtils.copyProperties(form, changes);
        validateLedgerId(changes.getLedgerId());
        validateParentId(changes.getParentId());
        validateDirection(changes.getDirection());
        validateNodeType(changes.getNodeType());
        validateStatus(changes.getStatus());

        if (changes.getCategoryCode() != null) {
            String code = changes.getCategoryCode().strip();
            validateLength(code, 64, "分类编码");
            changes.setCategoryCode(code);
        }
        changes.setCategoryName(validateRequiredText(changes.getCategoryName(), 64, "分类名称", creating));
        validateLength(changes.getBadgeText(), 32, "分类标签");
        validateLength(changes.getKeywords(), 255, "匹配关键字");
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
        validateBudget(changes.getMonthlyBudget());
        return changes;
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

    private void validateBudget(BigDecimal budget) {
        if (budget == null) {
            return;
        }
        if (budget.signum() < 0) {
            throw new HpwtopException("每月预算限额不能为负数", 400);
        }
        if (budget.compareTo(MAX_BUDGET) > 0 || budget.stripTrailingZeros().scale() > 2) {
            throw new HpwtopException("每月预算限额须精确到分，且整数部分不能超过 12 位", 400);
        }
    }

    private void validateLedgerId(Long ledgerId) {
        if (ledgerId != null && ledgerId < GLOBAL_LEDGER_ID) {
            throw new HpwtopException("账本 ID 无效", 400);
        }
    }

    private void validateParentId(Long parentId) {
        if (parentId != null && parentId < ROOT_ID) {
            throw new HpwtopException("父级分类 ID 无效", 400);
        }
    }

    private void validateDirection(Integer direction) {
        if (direction != null && direction != DIRECTION_EXPENSE && direction != DIRECTION_INCOME) {
            throw new HpwtopException("收支方向必须为 1（支出）或 2（收入）", 400);
        }
    }

    private void validateNodeType(Integer nodeType) {
        if (nodeType != null && (nodeType < 1 || nodeType > 3)) {
            throw new HpwtopException("节点类型必须为 1、2 或 3", 400);
        }
    }

    private void validateStatus(Integer status) {
        if (status != null && status != 0 && status != 1) {
            throw new HpwtopException("状态必须为 0 或 1", 400);
        }
    }
}
