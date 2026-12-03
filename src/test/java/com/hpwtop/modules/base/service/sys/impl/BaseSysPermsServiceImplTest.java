package com.hpwtop.modules.base.service.sys.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.hpwtop.core.cache.HpwtopCache;
import com.hpwtop.core.security.DataScopeContext;
import com.hpwtop.modules.base.entity.sys.*;
import com.hpwtop.modules.base.mapper.sys.*;
import com.mybatisflex.core.FlexGlobalConfig;
import com.mybatisflex.core.mybatis.FlexConfiguration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import javax.sql.DataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BaseSysPermsServiceImplTest {
    private BaseSysUserMapper users;
    private BaseSysUserRoleMapper assignments;
    private BaseSysRoleMapper roles;
    private BaseSysRoleDepartmentMapper roleDepartments;
    private BaseSysDepartmentMapper departments;
    private BaseSysPermsServiceImpl service;
    private BaseSysUserEntity user;

    @BeforeAll
    static void initializeMapperMetadata() {
        if (FlexGlobalConfig.getDefaultConfig().getConfiguration() == null) {
            FlexConfiguration configuration = new FlexConfiguration();
            configuration.setEnvironment(new Environment("scope-test",
                new JdbcTransactionFactory(), mock(DataSource.class)));
            FlexGlobalConfig.getDefaultConfig().setConfiguration(configuration);
        }
    }

    @BeforeEach
    void setUp() {
        users = mock(BaseSysUserMapper.class);
        assignments = mock(BaseSysUserRoleMapper.class);
        roles = mock(BaseSysRoleMapper.class);
        roleDepartments = mock(BaseSysRoleDepartmentMapper.class);
        departments = mock(BaseSysDepartmentMapper.class);
        service = new BaseSysPermsServiceImpl(mock(HpwtopCache.class), users, assignments,
            mock(BaseSysMenuMapper.class), mock(BaseSysRoleMenuMapper.class), roleDepartments,
            departments, roles, mock(ExecutorService.class));
        user = new BaseSysUserEntity();
        user.setId(10L);
        user.setUsername("operator");
        user.setDepartmentId(20L);
        user.setStatus(1);
        when(users.selectOneById(10L)).thenReturn(user);
        BaseSysUserRoleEntity assignment = new BaseSysUserRoleEntity();
        assignment.setUserId(10L);
        assignment.setRoleId(2L);
        when(assignments.selectListByQuery(any())).thenReturn(List.of(assignment));
    }

    @Test
    void adminAndAllDataRolesCanAccessAllData() {
        user.setUsername("admin");
        assertTrue(service.resolveDataScope(10L).isAll());
        user.setUsername("operator");
        for (int mode : new int[]{1, 4}) {
            BaseSysRoleEntity role = role(mode == 1 ? 2L : 1L, mode);
            when(roles.selectListByQuery(any())).thenReturn(List.of(role));
            assertTrue(service.resolveDataScope(10L).isAll());
        }
    }

    @Test
    void missingOrDisabledUsersCannotAccessAnyData() {
        assertFalse(service.resolveDataScope(null).canAccessUser(10L));
        assertFalse(service.resolveDataScope(99L).canAccessUser(99L));
        user.setStatus(0);
        assertFalse(service.resolveDataScope(10L).canAccessUser(10L));
    }

    @Test
    void missingAndUnknownRolesOnlyAllowOwnData() {
        when(roles.selectListByQuery(any())).thenReturn(List.of(role(2L, null)));
        assertEquals(Set.of(10L), service.resolveDataScope(10L).effectiveUserIds());
        when(roles.selectListByQuery(any())).thenReturn(List.of(role(2L, 99)));
        assertFalse(service.resolveDataScope(10L).canAccessUser(11L));
        when(assignments.selectListByQuery(any())).thenReturn(List.of());
        assertEquals(Set.of(10L), service.resolveDataScope(10L).effectiveUserIds());
    }

    @Test
    void ownDepartmentDoesNotExpandToChildDepartments() {
        when(roles.selectListByQuery(any())).thenReturn(List.of(role(2L, 3)));
        BaseSysUserEntity colleague = new BaseSysUserEntity();
        colleague.setId(11L);
        when(users.selectListByQuery(any())).thenReturn(List.of(colleague));
        DataScopeContext scope = service.resolveDataScope(10L);
        assertEquals(Set.of(20L), scope.getDepartmentIds());
        assertEquals(Set.of(10L, 11L), scope.effectiveUserIds());
        assertFalse(scope.canAccessUser(99L));
        verify(departments, never()).selectAll();
    }

    @Test
    void combinesDepartmentTreeAndCustomDepartmentsWithoutExpandingCustomChildren() {
        when(roles.selectListByQuery(any())).thenReturn(List.of(role(2L, 2), role(3L, 5)));
        when(departments.selectAll()).thenReturn(List.of(
            department(20L, 0L), department(21L, 20L), department(22L, 21L),
            department(30L, 0L), department(31L, 30L)));
        BaseSysRoleDepartmentEntity custom = new BaseSysRoleDepartmentEntity();
        custom.setRoleId(3L);
        custom.setDepartmentId(30L);
        when(roleDepartments.selectListByQuery(any())).thenReturn(List.of(custom));
        DataScopeContext scope = service.resolveDataScope(10L);
        assertEquals(Set.of(20L, 21L, 22L, 30L), scope.getDepartmentIds());
        assertFalse(scope.canAccessDepartment(31L));
        assertTrue(scope.canAccessUser(10L));
        assertFalse(scope.isAll());
    }

    private static BaseSysRoleEntity role(Long id, Integer mode) {
        BaseSysRoleEntity role = new BaseSysRoleEntity();
        role.setId(id);
        role.setDataScope(mode);
        return role;
    }

    private static BaseSysDepartmentEntity department(Long id, Long parentId) {
        BaseSysDepartmentEntity department = new BaseSysDepartmentEntity();
        department.setId(id);
        department.setParentId(parentId);
        return department;
    }
}
