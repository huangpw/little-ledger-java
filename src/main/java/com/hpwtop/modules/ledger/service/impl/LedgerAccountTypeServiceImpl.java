package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.base.entity.sys.BaseSysUserEntity;
import com.hpwtop.modules.base.mapper.sys.BaseSysUserMapper;
import com.hpwtop.modules.ledger.mapper.LedgerAccountTypeMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountTypeEntity;
import com.hpwtop.modules.user.entity.UserInfoEntity;
import com.hpwtop.modules.user.mapper.UserInfoMapper;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class LedgerAccountTypeServiceImpl implements LedgerAccountTypeService {
    private static final long ROOT_ID = 0L;
    private static final long SYSTEM_USER_ID = 0L;
    private static final long GLOBAL_LEDGER_ID = 0L;
    private static final int MAX_PATH_LENGTH = 500;
    private static final Set<String> ICON_TYPES = Set.of("font", "svg", "url");

    private final LedgerAccountTypeMapper mapper;
    private final BaseSysUserMapper sysUserMapper;
    private final UserInfoMapper userInfoMapper;
    private final DataScopeHelper dataScopeHelper;
    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public Long add(LedgerAccountTypeForm form, Long operatorId) {
        LedgerAccountTypeEntity entity = validatedChanges(form, true);
        boolean admin = isAdminUser();
        boolean allScope = admin && dataScopeHelper.isAllDataScope();
        if (Boolean.TRUE.equals(form.getIsSystem()) && !allScope) {
            throw new HpwtopException("无权设置系统预设账户类型", 403);
        }
        long ownerUserId = admin
            ? (form.getUserId() == null ? (allScope ? SYSTEM_USER_ID : operatorId) : form.getUserId())
            : operatorId;
        if (ownerUserId < SYSTEM_USER_ID) {
            throw new HpwtopException("用户 ID 无效", 400);
        }
        if (ownerUserId == SYSTEM_USER_ID) {
            if (!allScope) {
                throw new HpwtopException("无权创建系统级账户类型", 403);
            }
        } else {
            dataScopeHelper.assertCanAccessUser(operatorId, ownerUserId);
        }

        boolean isSystem = Boolean.TRUE.equals(form.getIsSystem()) || ownerUserId == SYSTEM_USER_ID;
        long ledgerId = isSystem
            ? GLOBAL_LEDGER_ID
            : (entity.getLedgerId() == null ? GLOBAL_LEDGER_ID : entity.getLedgerId());
        if (ledgerId < GLOBAL_LEDGER_ID) {
            throw new HpwtopException("账本 ID 无效", 400);
        }
        mapper.lockForTreeWrite();
        validateUniqueTypeCode(ownerUserId, ledgerId, entity.getTypeCode(), null);
        long parentId = entity.getParentId() == null ? ROOT_ID : entity.getParentId();
        setParent(entity, parentId, findParent(parentId, operatorId));
        entity.setId(null);
        entity.setUserId(ownerUserId);
        entity.setLedgerId(ledgerId);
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
        boolean admin = isAdminUser();
        mapper.lockForTreeWrite();
        LedgerAccountTypeEntity current = findTypeForWrite(changes.getId(), operatorId, admin);
        if (changes.getIsSystem() != null && !changes.getIsSystem().equals(current.getIsSystem())
            && (!admin || !dataScopeHelper.isAllDataScope())) {
            throw new HpwtopException("无权设置系统预设账户类型", 403);
        }
        boolean effectiveIsSystem = changes.getIsSystem() != null
            ? Boolean.TRUE.equals(changes.getIsSystem())
            : Boolean.TRUE.equals(current.getIsSystem());
        boolean isSystemOwner = effectiveIsSystem
            || current.getUserId() == null
            || current.getUserId() == SYSTEM_USER_ID;
        long effectiveLedgerId;
        if (isSystemOwner) {
            effectiveLedgerId = GLOBAL_LEDGER_ID;
            changes.setLedgerId(GLOBAL_LEDGER_ID);
        } else {
            effectiveLedgerId = current.getLedgerId() == null ? GLOBAL_LEDGER_ID : current.getLedgerId();
            changes.setLedgerId(null);
        }
        if (changes.getTypeCode() != null) {
            validateUniqueTypeCode(current.getUserId(), effectiveLedgerId, changes.getTypeCode(), current.getId());
        }
        changes.setUserId(null);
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
        QueryWrapper targetQuery = activeNodes().in(LedgerAccountTypeEntity::getId, targetIds);
        dataScopeHelper.applyUserScope(targetQuery, operatorId, LedgerAccountTypeEntity::getUserId, LedgerAccountTypeEntity::getId);
        List<LedgerAccountTypeEntity> targets = mapper.selectListByQuery(targetQuery);
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分账户类型不存在或无权删除", 404);
        }
        if (targets.stream().anyMatch(item -> Boolean.TRUE.equals(item.getIsSystem()))) {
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
        QueryWrapper query = readableNodes(HpwtopSecurityUtil.getCurrentUserId())
            .eq(LedgerAccountTypeEntity::getId, id);
        LedgerAccountTypeEntity entity = mapper.selectOneByQuery(query);
        if (entity == null) {
            throw new HpwtopException("账户类型不存在", 404);
        }
        populateUserNames(List.of(entity));
        return entity;
    }

    @Override
    public List<LedgerAccountTypeEntity> list(LedgerAccountTypeQueryForm form) {
        List<LedgerAccountTypeEntity> records = mapper.selectListByQuery(listQuery(form));
        populateUserNames(records);
        return records;
    }

    @Override
    public PageResult<LedgerAccountTypeEntity> page(LedgerAccountTypeQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        var result = mapper.paginate(page, size, listQuery(form));
        populateUserNames(result.getRecords());
        return PageResult.of(result);
    }

    private void populateUserNames(List<LedgerAccountTypeEntity> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        Set<Long> userIds = new HashSet<>();
        Set<Long> ledgerIds = new HashSet<>();
        for (LedgerAccountTypeEntity item : list) {
            if (item.getUserId() != null && item.getUserId() > SYSTEM_USER_ID) {
                userIds.add(item.getUserId());
            }
            if (item.getLedgerId() != null && item.getLedgerId() > GLOBAL_LEDGER_ID) {
                ledgerIds.add(item.getLedgerId());
            }
        }
        Map<Long, String> userNameMap = resolveUserNames(userIds);
        Map<Long, String> ledgerShortNameMap = resolveLedgerShortNames(ledgerIds);
        for (LedgerAccountTypeEntity item : list) {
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

    private Map<Long, String> resolveLedgerShortNames(Set<Long> ledgerIds) {
        Map<Long, String> result = new HashMap<>();
        if (ledgerIds == null || ledgerIds.isEmpty() || jdbcTemplate == null) {
            return result;
        }
        String placeholders = String.join(",", java.util.Collections.nCopies(ledgerIds.size(), "?"));
        Object[] args = ledgerIds.toArray();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
            "SELECT id, COALESCE(NULLIF(BTRIM(short_name), ''), name) AS short_name "
                + "FROM ledger_book WHERE id IN (" + placeholders + ")",
            args);
        for (Map<String, Object> row : rows) {
            Object idObj = row.get("id");
            Object nameObj = row.get("short_name");
            if (idObj instanceof Number num && nameObj != null) {
                String shortName = nameObj.toString().strip();
                if (StringUtils.hasText(shortName)) {
                    result.put(num.longValue(), shortName);
                }
            }
        }
        return result;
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
        LedgerAccountTypeEntity parent = findParent(parentId, operatorId);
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

    private LedgerAccountTypeEntity findParent(long parentId, Long operatorId) {
        if (parentId == ROOT_ID) {
            return null;
        }
        LedgerAccountTypeEntity parent = mapper.selectOneByQuery(
            readableNodes(operatorId).eq(LedgerAccountTypeEntity::getId, parentId));
        if (parent == null) {
            throw new HpwtopException("父级账户类型不存在", 400);
        }
        return parent;
    }

    private LedgerAccountTypeEntity findTypeForWrite(Long id, Long operatorId, boolean admin) {
        if (id == null || id <= ROOT_ID) {
            throw new HpwtopException("账户类型 ID 无效", 400);
        }
        QueryWrapper query = activeNodes().eq(LedgerAccountTypeEntity::getId, id);
        dataScopeHelper.applyUserScope(query, operatorId, LedgerAccountTypeEntity::getUserId, LedgerAccountTypeEntity::getId);
        LedgerAccountTypeEntity entity = mapper.selectOneByQuery(query);
        if (entity == null) {
            throw new HpwtopException("账户类型不存在或无权修改", 404);
        }
        if ((!admin || !dataScopeHelper.isAllDataScope()) && Boolean.TRUE.equals(entity.getIsSystem())) {
            throw new HpwtopException("无权修改系统预设账户类型", 403);
        }
        return entity;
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

    private void validateUniqueTypeCode(Long userId, Long ledgerId, String typeCode, Long excludeId) {
        long ownerId = userId == null ? SYSTEM_USER_ID : userId;
        long ownerLedgerId = ledgerId == null ? GLOBAL_LEDGER_ID : ledgerId;
        QueryWrapper query = activeNodes()
            .eq(LedgerAccountTypeEntity::getUserId, ownerId)
            .eq(LedgerAccountTypeEntity::getLedgerId, ownerLedgerId)
            .eq(LedgerAccountTypeEntity::getTypeCode, typeCode);
        if (excludeId != null) {
            query.ne(LedgerAccountTypeEntity::getId, excludeId);
        }
        if (mapper.selectCountByQuery(query) > 0) {
            throw new HpwtopException("类型编码已存在", 400);
        }
    }

    private boolean isAdminUser() {
        return HpwtopSecurityUtil.getCurrentUserType() == UserTypeEnum.ADMIN;
    }

    private QueryWrapper activeNodes() {
        return QueryWrapper.create().eq(LedgerAccountTypeEntity::getIsDeleted, false);
    }

    /**
     * 非全权限用户（如新注册的游客用户）如果名下已复制了独立账户类型，则仅查数据权限范围内的个人/部门数据，
     * 避免与 user_id = 0 的系统预设重复展示；若尚未复制则兼容回退包含系统预设。
     */
    private QueryWrapper readableNodes(Long operatorId) {
        QueryWrapper query = activeNodes();
        if (dataScopeHelper.isAllDataScope()) {
            return query;
        }
        QueryWrapper ownCheck = activeNodes();
        dataScopeHelper.applyUserScope(ownCheck, operatorId, LedgerAccountTypeEntity::getUserId, LedgerAccountTypeEntity::getId);
        if (mapper.selectCountByQuery(ownCheck) > 0) {
            dataScopeHelper.applyUserScope(query, operatorId, LedgerAccountTypeEntity::getUserId, LedgerAccountTypeEntity::getId);
        } else {
            dataScopeHelper.applyUserScopeIncludingSystem(query, operatorId, LedgerAccountTypeEntity::getUserId, SYSTEM_USER_ID);
        }
        return query;
    }

    private QueryWrapper listQuery(LedgerAccountTypeQueryForm form) {
        Long operatorId = HpwtopSecurityUtil.getCurrentUserId();
        boolean admin = isAdminUser();
        QueryWrapper query = readableNodes(operatorId);
        if (form != null) {
            if (admin && form.getUserId() != null) {
                if (form.getUserId() < SYSTEM_USER_ID) {
                    throw new HpwtopException("用户 ID 无效", 400);
                }
                query.eq(LedgerAccountTypeEntity::getUserId, form.getUserId());
            }
            if (form.getLedgerId() != null) {
                if (form.getLedgerId() < GLOBAL_LEDGER_ID) {
                    throw new HpwtopException("账本 ID 无效", 400);
                }
                query.eq(LedgerAccountTypeEntity::getLedgerId, form.getLedgerId());
            }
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
