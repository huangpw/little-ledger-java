package com.hpwtop.modules.base.service.sys.impl;

import static com.hpwtop.modules.base.entity.sys.table.BaseSysMenuEntityTableDef.BASE_SYS_MENU_ENTITY;
import static com.hpwtop.modules.base.entity.sys.table.BaseSysRoleMenuEntityTableDef.BASE_SYS_ROLE_MENU_ENTITY;
import static com.hpwtop.modules.base.entity.sys.table.BaseSysUserRoleEntityTableDef.BASE_SYS_USER_ROLE_ENTITY;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.hpwtop.core.cache.HpwtopCache;
import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.security.DataScopeContext;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.core.util.SpringContextUtils;
import com.hpwtop.modules.base.entity.sys.*;
import com.hpwtop.modules.base.mapper.sys.*;
import com.hpwtop.modules.base.service.sys.BaseSysPermsService;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.row.Row;
import java.util.*;
import java.util.concurrent.ExecutorService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BaseSysPermsServiceImpl implements BaseSysPermsService {
    final private HpwtopCache hpwtopCache;

    final private BaseSysUserMapper baseSysUserMapper;

    final private BaseSysUserRoleMapper baseSysUserRoleMapper;

    final private BaseSysMenuMapper baseSysMenuMapper;

    final private BaseSysRoleMenuMapper baseSysRoleMenuMapper;

    final private BaseSysRoleDepartmentMapper baseSysRoleDepartmentMapper;

    final private BaseSysDepartmentMapper baseSysDepartmentMapper;

    final private BaseSysRoleMapper baseSysRoleMapper;

    final private ExecutorService cachedThreadPool;

    @Override
    public DataScopeContext resolveDataScope(Long userId) {
        DataScopeContext scope = DataScopeContext.builder().currentUserId(userId).build();
        if (userId == null || userId <= 0) {
            return scope;
        }
        BaseSysUserEntity user = baseSysUserMapper.selectOneById(userId);
        if (user == null || !Integer.valueOf(1).equals(user.getStatus())) {
            return scope;
        }
        if ("admin".equals(user.getUsername())) {
            return DataScopeContext.all(userId);
        }
        List<BaseSysUserRoleEntity> assignments = baseSysUserRoleMapper.selectListByQuery(
            QueryWrapper.create().eq(BaseSysUserRoleEntity::getUserId, userId));
        Set<Long> roleIds = new LinkedHashSet<>();
        assignments.forEach(assignment -> roleIds.add(assignment.getRoleId()));
        roleIds.remove(null);
        if (roleIds.isEmpty()) {
            return DataScopeContext.selfOnly(userId);
        }
        List<BaseSysRoleEntity> roles = baseSysRoleMapper.selectListByQuery(
            QueryWrapper.create().in(BaseSysRoleEntity::getId, roleIds));
        Set<Long> customRoleIds = new LinkedHashSet<>();
        Set<Long> descendantRoots = new LinkedHashSet<>();
        scope.setIncludeSelf(true);
        for (BaseSysRoleEntity role : roles) {
            int mode = role.getDataScope() == null ? DataScopeContext.SCOPE_SELF_ONLY : role.getDataScope();
            if (Long.valueOf(1L).equals(role.getId()) || "SUPER_ADMIN".equals(role.getLabel())
                || mode == DataScopeContext.SCOPE_ALL) {
                return DataScopeContext.all(userId);
            }
            if (mode == DataScopeContext.SCOPE_DEPT_AND_CHILD || mode == DataScopeContext.SCOPE_DEPT_ONLY) {
                Long departmentId = user.getDepartmentId();
                if (departmentId != null && departmentId > 0) {
                    scope.getDepartmentIds().add(departmentId);
                    if (mode == DataScopeContext.SCOPE_DEPT_AND_CHILD) {
                        descendantRoots.add(departmentId);
                    }
                }
            } else if (mode == DataScopeContext.SCOPE_CUSTOM_DEPT) {
                customRoleIds.add(role.getId());
            }
        }
        if (!customRoleIds.isEmpty()) {
            baseSysRoleDepartmentMapper.selectListByQuery(QueryWrapper.create()
                .in(BaseSysRoleDepartmentEntity::getRoleId, customRoleIds)).stream()
                .map(BaseSysRoleDepartmentEntity::getDepartmentId)
                .filter(id -> id != null && id > 0)
                .forEach(scope.getDepartmentIds()::add);
        }
        if (!descendantRoots.isEmpty()) {
            List<BaseSysDepartmentEntity> departments = baseSysDepartmentMapper.selectAll();
            boolean expanded;
            do {
                expanded = false;
                for (BaseSysDepartmentEntity department : departments) {
                    if (department.getId() != null && descendantRoots.contains(department.getParentId())) {
                        expanded |= descendantRoots.add(department.getId());
                    }
                }
            } while (expanded);
            scope.getDepartmentIds().addAll(descendantRoots);
        }
        if (!scope.getDepartmentIds().isEmpty()) {
            baseSysUserMapper.selectListByQuery(QueryWrapper.create()
                .in(BaseSysUserEntity::getDepartmentId, scope.getDepartmentIds())
                .eq(BaseSysUserEntity::getStatus, 1)).stream()
                .map(BaseSysUserEntity::getId)
                .filter(Objects::nonNull)
                .forEach(scope.getUserIds()::add);
        }
        scope.getUserIds().add(userId);
        return scope;
    }

    @Override
    public DataScopeContext getCurrentDataScope() {
        Long userId = HpwtopSecurityUtil.getCurrentUserId();
        if (HpwtopSecurityUtil.getCurrentUserType() != UserTypeEnum.ADMIN) {
            return DataScopeContext.selfOnly(userId);
        }
        Object cached = hpwtopCache.get("admin:dataScope:" + userId);
        if (cached instanceof DataScopeContext scope && Objects.equals(scope.getCurrentUserId(), userId)) {
            return scope;
        }
        DataScopeContext scope = resolveDataScope(userId);
        hpwtopCache.set("admin:dataScope:" + userId, scope, 60);
        return scope;
    }

    @Override
    public Long[] loginDepartmentIds() {
        DataScopeContext scope = getCurrentDataScope();
        if (scope.isAll()) {
            return baseSysDepartmentMapper.selectAll().stream().map(BaseSysDepartmentEntity::getId)
                .toArray(Long[]::new);
        }
        return scope.getDepartmentIds().toArray(Long[]::new);
    }

    @Override
    public Long[] getDepartmentIdsByRoleIds(Long[] roleIds) {
        return getLongs(roleIds);
    }

    private Long[] getLongs(Long[] roleIds) {
        if (ObjectUtil.isEmpty(roleIds)) {
            return new Long[]{};
        }
        QueryWrapper queryWrapper = QueryWrapper.create();
        if (!CollUtil.toList(roleIds).contains(1L)) {
            queryWrapper.in(BaseSysRoleDepartmentEntity::getRoleId, (Object) roleIds);
        }
        return baseSysRoleDepartmentMapper
            .selectListByQuery(queryWrapper)
            .stream().map(BaseSysRoleDepartmentEntity::getDepartmentId).toArray(Long[]::new);
    }

    @Override
    public Long[] getDepartmentIdsByRoleIds(Long userId) {
        DataScopeContext scope = resolveDataScope(userId);
        if (scope.isAll()) {
            return baseSysDepartmentMapper.selectAll().stream().map(BaseSysDepartmentEntity::getId)
                .toArray(Long[]::new);
        }
        return scope.getDepartmentIds().toArray(Long[]::new);
    }

    @Override
    public Long[] getDepartmentIdsByUserId(Long userId) {
        return (Long[]) hpwtopCache.get("admin:department:" + userId);
    }

    @Override
    public String[] getPermsCache(Long userId) {
        Object result = hpwtopCache.get("admin:perms:" + userId);
        if (ObjectUtil.isNotEmpty(result)) {
            return Convert.toStrArray(result);
        }
        return getPerms(userId);
    }

    @Override
    public Long[] getRoles(Long userId) {
        return getRoles(baseSysUserMapper.selectOneById(userId));
    }

    @Override
    public Long[] getRoles(String username) {
        return getRoles(
            baseSysUserMapper.selectOneByQuery(QueryWrapper.create().eq(BaseSysUserEntity::getUsername, username)));
    }

    @Override
    public Long[] getRoles(BaseSysUserEntity userEntity) {
        Long[] roleIds = null;
        if (!userEntity.getUsername().equals("admin")) {
            List<BaseSysUserRoleEntity> list = baseSysUserRoleMapper
                .selectListByQuery(QueryWrapper.create().eq(BaseSysUserRoleEntity::getUserId, userEntity.getId()));
            roleIds = list.stream().map(BaseSysUserRoleEntity::getRoleId).toArray(Long[]::new);
            if (Arrays.asList(roleIds).contains(1L)) {
                roleIds = null;
            }
        }
        return roleIds;
    }

    @Override
    public String[] getPerms(Long userId) {
        return getPerms(getRoles(userId));
    }

    @Override
    public String[] getPerms(Long[] roleIds) {
        List<BaseSysMenuEntity> menus = getMenus(roleIds);
        Set<String> perms = new HashSet<>();
        String[] permsData = menus.stream().map(BaseSysMenuEntity::getPerms)
            .filter(itemPerms -> !StrUtil.isEmpty(itemPerms)).toArray(String[]::new);
        for (String permData : permsData) {
            perms.addAll(Arrays.asList(permData.split(",")));
        }
        return ArrayUtil.toArray(perms, String.class);
    }

    @Override
    public List<BaseSysMenuEntity> getMenus(Long[] roleIds) {
        if (CollUtil.toList(roleIds).contains(1L)) {
            roleIds = null;
        }
        if (roleIds != null && roleIds.length == 0) {
            return new ArrayList<>();
        }

        QueryWrapper queryWrapper = QueryWrapper.create().select(BASE_SYS_MENU_ENTITY.ALL_COLUMNS).from(BASE_SYS_MENU_ENTITY);
        if (ObjectUtil.isNotEmpty(roleIds)) {
            queryWrapper.leftJoin(BASE_SYS_ROLE_MENU_ENTITY).on(BASE_SYS_MENU_ENTITY.ID.eq(BASE_SYS_ROLE_MENU_ENTITY.MENU_ID)).and(BASE_SYS_ROLE_MENU_ENTITY.ROLE_ID.in((Object) roleIds));
        }
        return baseSysMenuMapper.selectListByQuery(queryWrapper.groupBy(BASE_SYS_MENU_ENTITY.ID).orderBy(BASE_SYS_MENU_ENTITY.ORDER_NUM, false));
    }

    @Override
    public List<BaseSysMenuEntity> getMenus(Long userId) {
        return getMenus(getRoles(userId));
    }

    @Override
    public List<BaseSysMenuEntity> getMenus(String username) {
        BaseSysUserEntity sysUserEntity = baseSysUserMapper
            .selectOneByQuery(QueryWrapper.create().eq(BaseSysUserEntity::getUsername, username));
        return getMenus(sysUserEntity.getId());
    }

    @Override
    public String[] getAllPerms() {
        return getPerms((Long[]) null);
    }

    @Override
    public Dict permmenu(Long adminUserId) {
        return Dict.create().set("menus", getMenus(adminUserId)).set("perms", getPerms(adminUserId));
    }

    @Override
    public void updatePerms(Long roleId, Long[] menuIdList, Long[] departmentIds) {
        // 更新菜单权限
        baseSysRoleMenuMapper.deleteByQuery(QueryWrapper.create().eq(BaseSysRoleMenuEntity::getRoleId, roleId));
        List<BaseSysRoleMenuEntity> batchRoleMenuList = new ArrayList<>();
        if (menuIdList != null) {
            for (Long menuId : menuIdList) {
                BaseSysRoleMenuEntity roleMenuEntity = new BaseSysRoleMenuEntity();
                roleMenuEntity.setRoleId(roleId);
                roleMenuEntity.setMenuId(menuId);
                batchRoleMenuList.add(roleMenuEntity);
            }
        }
        if (ObjectUtil.isNotEmpty(batchRoleMenuList)) {
            baseSysRoleMenuMapper.insertBatch(batchRoleMenuList);
        }
        // 更新部门权限
        baseSysRoleDepartmentMapper
            .deleteByQuery(QueryWrapper.create().eq(BaseSysRoleDepartmentEntity::getRoleId, roleId));
        List<BaseSysRoleDepartmentEntity> batchRoleDepartmentList = new ArrayList<>();
        if (departmentIds != null) {
            for (Long departmentId : departmentIds) {
                BaseSysRoleDepartmentEntity roleDepartmentEntity = new BaseSysRoleDepartmentEntity();
                roleDepartmentEntity.setRoleId(roleId);
                roleDepartmentEntity.setDepartmentId(departmentId);
                batchRoleDepartmentList.add(roleDepartmentEntity);
            }
        }
        if (ObjectUtil.isNotEmpty(batchRoleDepartmentList)) {
            baseSysRoleDepartmentMapper.insertBatch(batchRoleDepartmentList);
        }
        cachedThreadPool.submit(() -> {
            // 刷新对应角色用户的权限
            List<BaseSysUserRoleEntity> userRoles = baseSysUserRoleMapper
                .selectListByQuery(QueryWrapper.create().eq(BaseSysUserRoleEntity::getRoleId, roleId));
            for (BaseSysUserRoleEntity userRole : userRoles) {
                refreshPerms(userRole.getUserId());
            }
        });
    }

    @Override
    public void updateUserRole(Long userId, Long[] roleIdList) {
        baseSysUserRoleMapper.deleteByQuery(QueryWrapper.create().eq(BaseSysUserRoleEntity::getUserId, userId));
        if (roleIdList == null) {
            roleIdList = new Long[0];
        }
        for (Long roleId : roleIdList) {
            BaseSysUserRoleEntity sysUserRoleEntity = new BaseSysUserRoleEntity();
            sysUserRoleEntity.setRoleId(roleId);
            sysUserRoleEntity.setUserId(userId);
            baseSysUserRoleMapper.insert(sysUserRoleEntity);
        }
        refreshPerms(userId);
    }

    @Override
    public void refreshPerms(Long userId) {
        hpwtopCache.del("admin:dataScope:" + userId);
        BaseSysUserEntity baseSysUserEntity = baseSysUserMapper.selectOneById(userId);
        if (baseSysUserEntity != null && baseSysUserEntity.getStatus() != 0) {
            SpringContextUtils.getBean(UserDetailsService.class).loadUserByUsername(baseSysUserEntity.getUsername());
        }
        if (baseSysUserEntity != null && baseSysUserEntity.getStatus() == 0) {
            HpwtopSecurityUtil.adminLogout(baseSysUserEntity.getId(), baseSysUserEntity.getUsername());
        }
    }

    @Async
    @Override
    public void refreshPermsByMenuId(Long menuId) {
        // 刷新超管权限、 找出这个菜单的所有用户、 刷新用户权限
        BaseSysUserEntity admin = baseSysUserMapper
            .selectOneByQuery(QueryWrapper.create().eq(BaseSysUserEntity::getUsername, "admin"));
        refreshPerms(admin.getId());
        List<Row> list = baseSysRoleMenuMapper.selectRowsByQuery(QueryWrapper.create().select(BASE_SYS_USER_ROLE_ENTITY.USER_ID)
            .from(BASE_SYS_ROLE_MENU_ENTITY).leftJoin(BASE_SYS_USER_ROLE_ENTITY)
            .on(BASE_SYS_ROLE_MENU_ENTITY.ROLE_ID.eq(BASE_SYS_USER_ROLE_ENTITY.ROLE_ID)).and(BASE_SYS_ROLE_MENU_ENTITY.MENU_ID.eq(menuId, ObjectUtil.isNotEmpty(menuId))).groupBy(BASE_SYS_USER_ROLE_ENTITY.USER_ID));
        for (Row row : list) {
            refreshPerms(row.getLong("userId"));
        }
    }

    @Override
    public void refreshPermsByRoleId(Long roleId) {
        // 找出角色对应的所有用户
        List<BaseSysUserRoleEntity> list = baseSysUserRoleMapper
            .selectListByQuery(QueryWrapper.create().eq(BaseSysUserRoleEntity::getRoleId, roleId));
        list.forEach(e -> {
            refreshPerms(e.getUserId());
        });
    }
}
