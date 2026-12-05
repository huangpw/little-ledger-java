package com.hpwtop.modules.base.security;

import cn.hutool.core.util.ObjectUtil;
import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.base.service.sys.BaseSysPermsService;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.ConfigAttribute;
import org.springframework.security.access.SecurityConfig;
import org.springframework.security.web.FilterInvocation;
import org.springframework.security.web.access.intercept.FilterInvocationSecurityMetadataSource;
import org.springframework.stereotype.Component;

/**
 * 权限资源管理器 为权限决断器提供支持
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MySecurityMetadataSource implements FilterInvocationSecurityMetadataSource {

    final private BaseSysPermsService baseSysPermsService;

    private Map<String, Collection<ConfigAttribute>> map = null;

    /**
     * 加载权限表中所有操作请求权限
     */
    public void loadResourceDefine() {
        map = new HashMap<>();
        Collection<ConfigAttribute> configAttributes;
        ConfigAttribute cfg;
        String[] perms = baseSysPermsService.getAllPerms();
        // 获取启用的权限操作请求
        for (String perm : perms) {
            configAttributes = new ArrayList<>();
            cfg = new SecurityConfig(perm);
            // 作为MyAccessDecisionManager类的decide的第三个参数
            configAttributes.add(cfg);
            // 用权限的path作为map的key，用ConfigAttribute的集合作为value
            map.put(perm.replaceAll(":", "/"), configAttributes);
        }
    }

    /**
     * 所有已登录用户（含普通用户）均可访问的通用只读/基础接口（仍受 JWT 登录校验保护，仅放行菜单按钮级权限校验）
     */
    private static final java.util.Set<String> AUTHENTICATED_COMMON_URLS = java.util.Set.of(
        "dict/info/data"
    );

    /**
     * 判定用户请求的url是否在权限表中 如果在权限表中，则返回给decide方法，用来判定用户是否有此权限 如果不在权限表中则放行
     *
     * @param o
     * @return
     * @throws IllegalArgumentException
     */
    @Override
    public Collection<ConfigAttribute> getAttributes(Object o) throws IllegalArgumentException {
        UserTypeEnum userTypeEnum = HpwtopSecurityUtil.getCurrentUserType();
        if (ObjectUtil.equal(userTypeEnum, UserTypeEnum.APP)) {
            // app用户不需要权限拦截
            return null;
        }
        if (map == null) {
            loadResourceDefine();
        }
        // Object中包含用户请求request
        String url = ((FilterInvocation) o).getRequestUrl();
        String path = url.replace("/admin/", "").split("[?]")[0];
        if (AUTHENTICATED_COMMON_URLS.contains(path)) {
            return null;
        }
        return map.get(path);
    }

    @Override
    public Collection<ConfigAttribute> getAllConfigAttributes() {
        return new ArrayList<>();
    }

    @Override
    public boolean supports(Class<?> aClass) {
        return true;
    }
}
