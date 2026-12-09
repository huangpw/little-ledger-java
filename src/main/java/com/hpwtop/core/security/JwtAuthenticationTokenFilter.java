package com.hpwtop.core.security;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.jwt.JWT;
import com.hpwtop.core.cache.HpwtopCache;
import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.security.jwt.JwtTokenUtil;
import com.hpwtop.core.security.jwt.JwtUser;
import com.hpwtop.core.util.PathUtils;
import com.hpwtop.modules.base.entity.sys.BaseSysUserEntity;
import com.hpwtop.modules.base.mapper.sys.BaseSysUserMapper;
import com.hpwtop.modules.user.entity.UserInfoEntity;
import com.hpwtop.modules.user.service.UserInfoService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Token过滤器
 */
@Order(1)
@Component
public class JwtAuthenticationTokenFilter extends OncePerRequestFilter {

    public static final String APP_TOKEN_REVOKED_PREFIX = "app:token:revoked:";

    private static final List<GrantedAuthority> APP_AUTHORITIES =
        List.of(new SimpleGrantedAuthority("ROLE_" + UserTypeEnum.APP.name()));

    private final JwtTokenUtil jwtTokenUtil;
    private final HpwtopCache hpwtopCache;
    private final IgnoredUrlsProperties ignoredUrlsProperties;
    private final UserInfoService userInfoService;
    private final BaseSysUserMapper baseSysUserMapper;

    public JwtAuthenticationTokenFilter(
        JwtTokenUtil jwtTokenUtil,
        HpwtopCache hpwtopCache,
        IgnoredUrlsProperties ignoredUrlsProperties,
        @Lazy UserInfoService userInfoService,
        @Lazy BaseSysUserMapper baseSysUserMapper
    ) {
        this.jwtTokenUtil = jwtTokenUtil;
        this.hpwtopCache = hpwtopCache;
        this.ignoredUrlsProperties = ignoredUrlsProperties;
        this.userInfoService = userInfoService;
        this.baseSysUserMapper = baseSysUserMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain)
            throws ServletException, IOException {
        String requestURI = request.getRequestURI();
        if (PathUtils.isMatch(ignoredUrlsProperties.getAdminAuthUrls(), requestURI)) {
            // 请求路径在忽略后台鉴权url里支持通配符，放行
            chain.doFilter(request, response);
            return;
        }
        String authToken = jwtTokenUtil.normalizeToken(request.getHeader("Authorization"));
        if (!StrUtil.isEmpty(authToken)) {
            try {
                JWT jwt = jwtTokenUtil.getTokenInfo(authToken);
                Object userType = jwt.getPayload("userType");
                if (Objects.equals(userType, UserTypeEnum.APP.name())) {
                    // app
                    handlerAppRequest(request, jwt, authToken);
                } else {
                    // admin
                    handlerAdminRequest(request, jwt, authToken);
                }
            } catch (Exception ignored) {
                // 非法或损坏的 token 保持未认证状态，由安全框架统一返回 401
            }
        }
        chain.doFilter(request, response);
    }

    /**
     * 处理app请求
     */
    private void handlerAppRequest(HttpServletRequest request, JWT jwt, String authToken) {
        Object userIdObj = jwt.getPayload("userId");
        String userId = userIdObj != null ? userIdObj.toString() : null;
        if (ObjectUtil.isNotEmpty(userId)
            && SecurityContextHolder.getContext().getAuthentication() == null) {
            if (!jwtTokenUtil.validateToken(authToken)) {
                return;
            }
            // 已退出登录撤销的 token 立即失效
            String jti = Convert.toStr(jwt.getPayload("jti"));
            if (StrUtil.isNotBlank(jti)
                && hpwtopCache.get(APP_TOKEN_REVOKED_PREFIX + jti) != null) {
                return;
            }
            UserDetails userDetails = hpwtopCache.get("app:userDetails:" + userId,
                JwtUser.class);
            // 永久令牌在缓存重启/失效时自动从数据库恢复有效用户态（优先 base_sys_user，兼容 user_info）
            if (userDetails == null && jwtTokenUtil.isPermanentToken(jwt)) {
                Long uid = Convert.toLong(userId);
                if (uid != null) {
                    BaseSysUserEntity sysUser = baseSysUserMapper.selectOneById(uid);
                    if (sysUser != null && Objects.equals(sysUser.getStatus(), 1)) {
                        JwtUser reloaded = new JwtUser(sysUser.getId(), APP_AUTHORITIES, true);
                        hpwtopCache.set("app:userDetails:" + userId, reloaded);
                        userDetails = reloaded;
                    } else {
                        UserInfoEntity entity = userInfoService.getById(uid);
                        if (entity != null && Objects.equals(entity.getStatus(), 1)) {
                            JwtUser reloaded = new JwtUser(entity.getId(), APP_AUTHORITIES, true);
                            hpwtopCache.set("app:userDetails:" + userId, reloaded);
                            userDetails = reloaded;
                        }
                    }
                }
            }
            if (userDetails != null && userDetails.isEnabled()) {
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    userDetails, null, userDetails.getAuthorities());
                authentication.setDetails(
                    new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
                request.setAttribute("userId", jwt.getPayload("userId"));
                request.setAttribute("tokenInfo", jwt);
                request.setAttribute("authToken", authToken);
            }
        }
    }

    /**
     * 处理后台请求
     */
    private void handlerAdminRequest(HttpServletRequest request, JWT jwt, String authToken) {
        Object usernameObj = jwt.getPayload("username");
        String username = usernameObj != null ? usernameObj.toString() : null;
        if (username != null
            && SecurityContextHolder.getContext().getAuthentication() == null) {
            UserDetails userDetails = hpwtopCache.get("admin:userDetails:" + username,
                JwtUser.class);
            Integer passwordV = Convert.toInt(jwt.getPayload("passwordVersion"));
            Integer rv = hpwtopCache.get("admin:passwordVersion:" + jwt.getPayload("userId"),
                Integer.class);
            if (jwtTokenUtil.validateToken(authToken, username) && Objects.equals(passwordV, rv)
                && userDetails != null) {
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    userDetails, null, userDetails.getAuthorities());
                authentication.setDetails(
                    new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
                request.setAttribute("adminUsername", jwt.getPayload("username"));
                request.setAttribute("adminUserId", jwt.getPayload("userId"));
                request.setAttribute("tokenInfo", jwt);
            }
        }
    }
}
