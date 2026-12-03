package com.hpwtop.modules.base.security;

import cn.hutool.core.util.ObjectUtil;
import com.hpwtop.core.cache.HpwtopCache;
import com.hpwtop.core.security.DataScopeContext;
import com.hpwtop.core.security.jwt.JwtUser;
import com.hpwtop.modules.base.entity.sys.BaseSysUserEntity;
import com.hpwtop.modules.base.service.sys.BaseSysPermsService;
import com.hpwtop.modules.base.service.sys.BaseSysUserService;
import com.mybatisflex.core.query.QueryWrapper;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

/**
 * 获得用户信息
 */
@Component
@RequiredArgsConstructor
public class JwtUserDetailsServiceImpl implements UserDetailsService {

    final private BaseSysUserService baseSysUserService;
    final private BaseSysPermsService baseSysPermsService;
    final private HpwtopCache hpwtopCache;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        BaseSysUserEntity sysUserEntity = baseSysUserService.getMapper().selectOneByQuery(
            QueryWrapper.create().eq(BaseSysUserEntity::getUsername, username)
                .eq(BaseSysUserEntity::getStatus, 1));
        if (ObjectUtil.isEmpty(sysUserEntity)) {
            throw new UsernameNotFoundException("用户名不存在");
        }
        List<GrantedAuthority> authority = new ArrayList<>();
        String[] perms = baseSysPermsService.getPerms(sysUserEntity.getId());
        for (String perm : perms) {
            authority.add(new SimpleGrantedAuthority(perm));
        }
        DataScopeContext dataScope = baseSysPermsService.resolveDataScope(sysUserEntity.getId());
        Long[] departmentIds = baseSysPermsService.getDepartmentIdsByRoleIds(sysUserEntity.getId());
        JwtUser jwtUser = new JwtUser(sysUserEntity.getId(), sysUserEntity.getUsername(), sysUserEntity.getPassword(),
            authority,
            sysUserEntity.getStatus() == 1);
        Long[] roleIds = baseSysPermsService.getRoles(sysUserEntity);
        hpwtopCache.set("admin:userDetails:" + jwtUser.getUsername(), jwtUser);
        hpwtopCache.set("admin:passwordVersion:" + sysUserEntity.getId(),
            sysUserEntity.getPasswordV());
        hpwtopCache.set("admin:userInfo:" + sysUserEntity.getId(), sysUserEntity);
        hpwtopCache.set("admin:department:" + sysUserEntity.getId(), departmentIds);
        hpwtopCache.set("admin:dataScope:" + sysUserEntity.getId(), dataScope);
        hpwtopCache.set("admin:roleIds:" + sysUserEntity.getId(), roleIds);
        return jwtUser;
    }
}
