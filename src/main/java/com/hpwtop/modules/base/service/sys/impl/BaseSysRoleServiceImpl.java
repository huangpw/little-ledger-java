package com.hpwtop.modules.base.service.sys.impl;

import cn.hutool.core.lang.Dict;
import cn.hutool.json.JSONObject;
import com.hpwtop.core.base.BaseServiceImpl;
import com.hpwtop.core.base.ModifyEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.security.DataScopeContext;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.base.entity.sys.BaseSysRoleDepartmentEntity;
import com.hpwtop.modules.base.entity.sys.BaseSysRoleEntity;
import com.hpwtop.modules.base.entity.sys.BaseSysRoleMenuEntity;
import com.hpwtop.modules.base.mapper.sys.BaseSysRoleDepartmentMapper;
import com.hpwtop.modules.base.mapper.sys.BaseSysRoleMapper;
import com.hpwtop.modules.base.mapper.sys.BaseSysRoleMenuMapper;
import com.hpwtop.modules.base.service.sys.BaseSysPermsService;
import com.hpwtop.modules.base.service.sys.BaseSysRoleService;
import com.mybatisflex.core.query.QueryWrapper;

import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 系统角色
 */
@RequiredArgsConstructor
@Service
public class BaseSysRoleServiceImpl extends BaseServiceImpl<BaseSysRoleMapper, BaseSysRoleEntity>
        implements BaseSysRoleService {

    final private BaseSysRoleMapper baseSysRoleMapper;

    final private BaseSysRoleMenuMapper baseSysRoleMenuMapper;

    final private BaseSysRoleDepartmentMapper baseSysRoleDepartmentMapper;

    final private BaseSysPermsService baseSysPermsService;

    @Override
    public Object add(JSONObject requestParams, BaseSysRoleEntity entity) {
        BaseSysRoleEntity checkLabel = getOne(QueryWrapper.create().eq(BaseSysRoleEntity::getLabel, entity.getLabel()));
        if (checkLabel != null) {
            throw new HpwtopException("标识已存在");
        }
        entity.setDataScope(validateDataScope(entity.getDataScope(), true));
        entity.setUserId((HpwtopSecurityUtil.getAdminUserInfo(requestParams).getLong("userId")));
        return super.add(requestParams, entity);
    }

    @Override
    public BaseSysRoleEntity info(Long id) {
        BaseSysRoleEntity roleEntity = getById(id);
        Long[] menuIdList = new Long[0];
        Long[] departmentIdList = new Long[0];
        if (roleEntity != null) {
            List<BaseSysRoleMenuEntity> list = baseSysRoleMenuMapper
                    .selectListByQuery(QueryWrapper.create().eq(BaseSysRoleMenuEntity::getRoleId, id, !id.equals(1L)));
            menuIdList = list.stream().map(BaseSysRoleMenuEntity::getMenuId).toArray(Long[]::new);

            List<BaseSysRoleDepartmentEntity> departmentEntities = baseSysRoleDepartmentMapper.selectListByQuery(
                    QueryWrapper.create().eq(BaseSysRoleDepartmentEntity::getRoleId, id, !id.equals(1L)));

            departmentIdList = departmentEntities.stream().map(BaseSysRoleDepartmentEntity::getDepartmentId)
                    .toArray(Long[]::new);
            
            
            roleEntity.setMenuIdList(Arrays.asList( menuIdList ));
            roleEntity.setDepartmentIdList(Arrays.asList(departmentIdList ));
            
        }
        
        return roleEntity;
    }

    @Override
    public boolean update(JSONObject requestParams, BaseSysRoleEntity entity) {
        if (entity != null && entity.getId() != null) {
            BaseSysRoleEntity existing = getById(entity.getId());
            if (existing != null && (Long.valueOf(1L).equals(existing.getId()) || "SUPER_ADMIN".equals(existing.getLabel()))) {
                throw new HpwtopException("内置超级管理员角色不可修改");
            }
            if (entity.getDataScope() != null) {
                entity.setDataScope(validateDataScope(entity.getDataScope(), false));
            }
        }
        return super.update(requestParams, entity);
    }

    @Override
    public boolean delete(JSONObject requestParams, Long... ids) {
        if (ids != null) {
            for (Long id : ids) {
                BaseSysRoleEntity existing = getById(id);
                if (existing != null && (Long.valueOf(1L).equals(existing.getId()) || "SUPER_ADMIN".equals(existing.getLabel()))) {
                    throw new HpwtopException("内置超级管理员角色不可删除");
                }
            }
        }
        return super.delete(requestParams, ids);
    }

    @Override
    public void modifyAfter(JSONObject requestParams, BaseSysRoleEntity baseSysRoleEntity, ModifyEnum type) {
        if (type == ModifyEnum.DELETE) {
            Long[] ids = requestParams.get("ids", Long[].class);
            for (Long id : ids) {
                baseSysPermsService.refreshPermsByRoleId(id);
            }
        } else {
            Integer scope = baseSysRoleEntity.getDataScope();
            Long[] deptIds = Integer.valueOf(DataScopeContext.SCOPE_CUSTOM_DEPT).equals(scope)
                    ? requestParams.get("departmentIdList", Long[].class)
                    : new Long[0];
            baseSysPermsService.updatePerms(baseSysRoleEntity.getId(), requestParams.get("menuIdList", Long[].class),
                    deptIds);
        }
    }

    private Integer validateDataScope(Integer dataScope, boolean creating) {
        if (dataScope == null) {
            return creating ? DataScopeContext.SCOPE_SELF_ONLY : null;
        }
        if (dataScope < DataScopeContext.SCOPE_ALL || dataScope > DataScopeContext.SCOPE_CUSTOM_DEPT) {
            throw new HpwtopException("数据权限范围必须为 1~5");
        }
        return dataScope;
    }

    @Override
    public Object list(JSONObject requestParams, QueryWrapper queryWrapper) {
        return baseSysRoleMapper.selectListByQuery(queryWrapper.ne(BaseSysRoleEntity::getId, 1L).and(qw -> {
            JSONObject object = HpwtopSecurityUtil.getAdminUserInfo(requestParams);
            qw.eq(BaseSysRoleEntity::getUserId, object.get("userId")).or(w -> {
                w.in(BaseSysRoleEntity::getId,
                        (Object) object.get("roleIds", Long[].class));
            });
        }, !HpwtopSecurityUtil.getAdminUsername().equals("admin")));
    }
}