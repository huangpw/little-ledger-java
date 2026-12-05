package com.hpwtop.modules.base.service.sys.impl;

import static com.hpwtop.modules.base.entity.sys.table.BaseSysDepartmentEntityTableDef.BASE_SYS_DEPARTMENT_ENTITY;
import static com.hpwtop.modules.base.entity.sys.table.BaseSysRoleEntityTableDef.BASE_SYS_ROLE_ENTITY;
import static com.hpwtop.modules.base.entity.sys.table.BaseSysUserEntityTableDef.BASE_SYS_USER_ENTITY;
import static com.hpwtop.modules.base.entity.sys.table.BaseSysUserRoleEntityTableDef.BASE_SYS_USER_ROLE_ENTITY;
import static com.mybatisflex.core.query.QueryMethods.groupConcat;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.MD5;
import cn.hutool.json.JSONObject;
import com.hpwtop.core.base.BaseServiceImpl;
import com.hpwtop.core.base.ModifyEnum;
import com.hpwtop.core.cache.HpwtopCache;
import com.hpwtop.core.exception.HpwtopPreconditions;
import com.hpwtop.core.security.DataScopeContext;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.core.util.DatabaseDialectUtils;
import com.hpwtop.modules.base.entity.sys.BaseSysDepartmentEntity;
import com.hpwtop.modules.base.entity.sys.BaseSysUserEntity;
import com.hpwtop.modules.base.mapper.sys.BaseSysDepartmentMapper;
import com.hpwtop.modules.base.mapper.sys.BaseSysUserMapper;
import com.hpwtop.modules.base.service.sys.BaseSysPermsService;
import com.hpwtop.modules.base.service.sys.BaseSysUserService;
import com.hpwtop.modules.ledger.service.LedgerUserInitService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateChain;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

/**
 * 系统用户
 */
@Service
@RequiredArgsConstructor
public class BaseSysUserServiceImpl extends BaseServiceImpl<BaseSysUserMapper, BaseSysUserEntity>
    implements BaseSysUserService {

    final private HpwtopCache hpwtopCache;

    final private BaseSysPermsService baseSysPermsService;

    final private BaseSysDepartmentMapper baseSysDepartmentMapper;

    final private LedgerUserInitService ledgerUserInitService;

    @Override
    public Object page(JSONObject requestParams, Page<BaseSysUserEntity> page, QueryWrapper qw) {
        String keyWord = requestParams.getStr("keyWord");
        Integer status = requestParams.getInt("status");
        Long[] departmentIds = requestParams.get("departmentIds", Long[].class);
        DataScopeContext scope = baseSysPermsService.getCurrentDataScope();
        boolean selfOnly = !scope.isAll() && scope.getDepartmentIds().isEmpty();
        Collection<Long> intersectionDep = Convert.toList(Long.class, departmentIds);
        if (!scope.isAll() && !selfOnly) {
            if (ArrayUtil.isNotEmpty(departmentIds)) {
                intersectionDep = CollUtil.intersection(
                    Convert.toList(Long.class, departmentIds),
                    scope.getDepartmentIds()
                );
            } else {
                intersectionDep = scope.getDepartmentIds();
            }
            HpwtopPreconditions.returnNoData(intersectionDep);
        }

        if (DatabaseDialectUtils.isPostgresql()) {
            // 兼容postgresql
            qw.select("base_sys_user.id","base_sys_user.create_time","base_sys_user.department_id",
                "base_sys_user.email","base_sys_user.head_img","base_sys_user.name","base_sys_user.nick_name",
                "base_sys_user.phone","base_sys_user.remark","base_sys_user.status",
                "base_sys_user.update_time","base_sys_user.username",
                "string_agg(base_sys_role.name, ', ') AS roleName",
                "base_sys_department.name AS departmentName"
            );
        } else {
            qw.select(BASE_SYS_USER_ENTITY.ALL_COLUMNS,
                groupConcat(BASE_SYS_ROLE_ENTITY.NAME).as("roleName"),
                BASE_SYS_DEPARTMENT_ENTITY.NAME.as("departmentName")
            );
        }

        qw.from(BASE_SYS_USER_ENTITY).leftJoin(BASE_SYS_USER_ROLE_ENTITY)
            .on(BASE_SYS_USER_ENTITY.ID.eq(BASE_SYS_USER_ROLE_ENTITY.USER_ID))
            .leftJoin(BASE_SYS_ROLE_ENTITY)
            .on(BASE_SYS_USER_ROLE_ENTITY.ROLE_ID.eq(BASE_SYS_ROLE_ENTITY.ID))
            .leftJoin(BASE_SYS_DEPARTMENT_ENTITY)
            .on(BASE_SYS_USER_ENTITY.DEPARTMENT_ID.eq(BASE_SYS_DEPARTMENT_ENTITY.ID));

        // 超级管理员可以在用户列表中查看自己的账号
        if (!HpwtopSecurityUtil.isSuperAdmin()) {
            qw.and(BASE_SYS_USER_ENTITY.USERNAME.ne("admin"));
        }
        // 筛选状态
        qw.and(BASE_SYS_USER_ENTITY.STATUS.eq(status, status != null));
        // 搜索关键字
        if (StrUtil.isNotEmpty(keyWord)) {
            qw.and(BASE_SYS_USER_ENTITY.NAME.like(keyWord)
                .or(BASE_SYS_USER_ENTITY.USERNAME.like(keyWord)));
        }
        // 过滤数据权限（本人数据仅查自己，部门类范围按部门交集过滤）
        if (selfOnly) {
            qw.and(BASE_SYS_USER_ENTITY.ID.eq(scope.getCurrentUserId()));
        } else {
            qw.and(BASE_SYS_USER_ENTITY.DEPARTMENT_ID.in(intersectionDep, CollUtil.isNotEmpty(intersectionDep)));
        }
        if (DatabaseDialectUtils.isPostgresql()) {
            // 兼容postgresql
            qw.groupBy("base_sys_user.id","base_sys_user.create_time","base_sys_user.department_id",
                "base_sys_user.email","base_sys_user.head_img","base_sys_user.name","base_sys_user.nick_name",
                "base_sys_user.phone","base_sys_user.remark","base_sys_user.status",
                "base_sys_user.update_time","base_sys_user.username",
                "base_sys_department.name");
        } else {
            qw.groupBy(BASE_SYS_USER_ENTITY.ID);
        }
        Page<BaseSysUserEntity> result = mapper.paginate(page, qw);
        result.getRecords().forEach(user -> user.setPassword(null));
        return result;
    }

    @Override
    public void personUpdate(Long userId, Dict body) {
        BaseSysUserEntity userEntity = getById(userId);
        HpwtopPreconditions.checkEmpty(userEntity, "用户不存在");
        userEntity.setNickName(body.getStr("nickName"));
        userEntity.setHeadImg(body.getStr("headImg"));
        // 修改密码
        if (StrUtil.isNotEmpty(body.getStr("password"))) {
            userEntity.setPassword(MD5.create().digestHex(body.getStr("password")));
            userEntity.setPasswordV(userEntity.getPasswordV() + 1);
            hpwtopCache.set("admin:passwordVersion:" + userId, userEntity.getPasswordV());
        }
        updateById(userEntity);
    }

    @Override
    public void move(Long departmentId, Long[] userIds) {
        UpdateChain.of(BaseSysUserEntity.class)
            .set(BaseSysUserEntity::getDepartmentId, departmentId)
            .in(BaseSysUserEntity::getId, (Object) userIds).update();
        if (userIds != null) {
            for (Long uid : userIds) {
                if (uid != null) {
                    baseSysPermsService.refreshPerms(uid);
                }
            }
        }
    }

    @Override
    public Long add(JSONObject requestParams, BaseSysUserEntity entity) {
        BaseSysUserEntity check = getOne(
            QueryWrapper.create().eq(BaseSysUserEntity::getUsername, entity.getUsername()));
        HpwtopPreconditions.check(check != null, "用户名已存在");
        entity.setPassword(MD5.create().digestHex(entity.getPassword()));
        super.add(requestParams, entity);
        if (entity.getId() != null && !"admin".equals(entity.getUsername())) {
            ledgerUserInitService.initDefaultLedgerDataForNewUser(
                entity.getId(), HpwtopSecurityUtil.getCurrentUserId());
        }
        return entity.getId();
    }

    @Override
    public boolean delete(JSONObject requestParams, Long... ids) {
        for (Long id : ids) {
            BaseSysUserEntity user = getById(id);
            HpwtopPreconditions.check(user != null && "admin".equals(user.getUsername()), "非法操作");
        }
        return super.delete(requestParams, ids);
    }

    @Override
    public boolean update(JSONObject requestParams, BaseSysUserEntity entity) {
        HpwtopPreconditions.check(
            StrUtil.isNotEmpty(entity.getUsername()) && entity.getUsername().equals("admin"),
            "非法操作");
        BaseSysUserEntity userEntity = getById(entity.getId());
        if (StrUtil.isNotEmpty(entity.getPassword())) {
            entity.setPasswordV(entity.getPasswordV() + 1);
            entity.setPassword(MD5.create().digestHex(entity.getPassword()));
            hpwtopCache.set("admin:passwordVersion:" + entity.getId(), entity.getPasswordV());
        } else {
            entity.setPassword(userEntity.getPassword());
            entity.setPasswordV(userEntity.getPasswordV());
        }
        // 被禁用
        if (entity.getStatus() == 0) {
            HpwtopSecurityUtil.adminLogout(entity);
        }
        return super.update(requestParams, entity);
    }

    @Override
    public void modifyAfter(JSONObject requestParams, BaseSysUserEntity baseSysUserEntity,
        ModifyEnum type) {
        if (type != ModifyEnum.DELETE && requestParams.get("roleIdList", Long[].class) != null) {
            // 刷新权限
            baseSysPermsService.updateUserRole(baseSysUserEntity.getId(),
                requestParams.get("roleIdList", Long[].class));
        }
    }

    @Override
    public BaseSysUserEntity info(Long id) {
        BaseSysUserEntity userEntity = getById(id);
        Long[] roleIdList = baseSysPermsService.getRoles(id);
        BaseSysDepartmentEntity departmentEntity = baseSysDepartmentMapper.selectOneById(
            userEntity.getDepartmentId());
        userEntity.setPassword(null);
        
        
        userEntity.setRoleIdList(roleIdList == null ? List.of() : List.of(roleIdList));
        userEntity.setDepartmentName(departmentEntity != null ? departmentEntity.getName() : userEntity.getDepartmentName()  );
        
        return userEntity;
    }
}
