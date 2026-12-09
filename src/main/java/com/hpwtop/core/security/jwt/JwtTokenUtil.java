package com.hpwtop.core.security.jwt;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTUtil;
import cn.hutool.jwt.JWTValidator;
import com.hpwtop.core.config.HpwtopProperties;
import com.hpwtop.modules.base.service.sys.BaseSysConfService;
import java.io.Serializable;
import java.util.Date;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * JWT工具类
 */
@Component
@RequiredArgsConstructor
public class JwtTokenUtil implements Serializable {

    final private HpwtopProperties hpwtopProperties;
    final private BaseSysConfService baseSysConfService;
    final String tokenKey = "JWT_SECRET_TOKEN";
    final String refreshTokenKey = "JWT_SECRET_REFRESH_TOKEN";

    public long getExpire() {
        return this.hpwtopProperties.getToken().getExpire();
    }

    public long getRefreshExpire() {
        return this.hpwtopProperties.getToken().getRefreshExpire();
    }

    public String getTokenSecret() {
        String secret = baseSysConfService.getValueWithCache(tokenKey);
        if (StrUtil.isBlank(secret)) {
            secret = StrUtil.uuid().replaceAll("-", "");
            baseSysConfService.setValue(tokenKey, secret);
        }
        return secret;
    }

    public String getRefreshTokenSecret() {
        String secret = baseSysConfService.getValueWithCache(refreshTokenKey);
        if (StrUtil.isBlank(secret)) {
            secret = StrUtil.uuid().replaceAll("-", "");
            baseSysConfService.setValue(refreshTokenKey, secret);
        }
        return secret;
    }

    /**
     * 规范化 Authorization 请求头，兼容直接传 token 与 Bearer 前缀
     */
    public String normalizeToken(String rawToken) {
        if (StrUtil.isBlank(rawToken)) {
            return null;
        }
        String trimmed = rawToken.trim();
        if (trimmed.regionMatches(true, 0, "Bearer ", 0, 7)) {
            trimmed = trimmed.substring(7).trim();
        }
        return StrUtil.isBlank(trimmed) ? null : trimmed;
    }

    /**
     * 生成令牌
     *
     * @param tokenInfo 保存的用户信息
     * @return 令牌
     */
    public String generateToken(Map<String, Object> tokenInfo) {
        tokenInfo.put("isRefresh", false);
        Date expirationDate = new Date(System.currentTimeMillis() + getExpire() * 1000);
        JWT jwt = JWT.create().setExpiresAt(expirationDate).setKey(getTokenSecret().getBytes())
                .setPayload("created", new Date());
        tokenInfo.forEach(jwt::setPayload);
        return jwt.sign();
    }

    /**
     * 生成永久有效令牌（默认永不过期，除非主动退出登录撤销）
     *
     * @param tokenInfo 保存的用户信息
     * @return 永久令牌
     */
    public String generatePermanentToken(Map<String, Object> tokenInfo) {
        tokenInfo.put("isRefresh", false);
        tokenInfo.put("permanent", true);
        if (!tokenInfo.containsKey("jti") || ObjectUtil.isEmpty(tokenInfo.get("jti"))) {
            tokenInfo.put("jti", StrUtil.uuid().replaceAll("-", ""));
        }
        JWT jwt = JWT.create().setKey(getTokenSecret().getBytes())
                .setPayload("created", new Date());
        tokenInfo.forEach(jwt::setPayload);
        return jwt.sign();
    }

    /**
     * 判断是否为永久有效令牌
     */
    public boolean isPermanentToken(JWT jwt) {
        if (jwt == null) {
            return false;
        }
        Object permanent = jwt.getPayload("permanent");
        return Boolean.TRUE.equals(permanent) || "true".equalsIgnoreCase(String.valueOf(permanent));
    }

    /**
     * 生成令牌
     *
     * @param tokenInfo 保存的用户信息
     * @return 令牌
     */
    public String generateRefreshToken(Map<String, Object> tokenInfo) {
        tokenInfo.put("isRefresh", true);
        Date expirationDate = new Date(System.currentTimeMillis() + getRefreshExpire() * 1000);
        JWT jwt = JWT.create().setExpiresAt(expirationDate).setKey(getRefreshTokenSecret().getBytes())
                .setPayload("created", new Date());
        tokenInfo.forEach(jwt::setPayload);
        return jwt.sign();
    }

    /**
     * 从令牌中获取用户名
     *
     * @param token 令牌
     * @return 用户名
     */
    public String getUsernameFromToken(String token) {
        JWT jwt = JWT.of(token);
        return jwt.getPayload("username").toString();
    }

    /**
     * 获得token信息
     *
     * @param token 令牌
     * @return token信息
     */
    public JWT getTokenInfo(String token) {
        return JWT.of(token);
    }

    /**
     * 判断令牌是否过期
     *
     * @param token 令牌
     * @return 是否过期
     */
    public Boolean isTokenExpired(String token) {
        try {
            JWT jwt = JWT.of(token);
            if (isPermanentToken(jwt)) {
                return false;
            }
            JWTValidator.of(token).validateDate(DateUtil.date());
            return false;
        } catch (Exception e) {
            return true;
        }
    }

    /**
     * 验证令牌
     *
     * @param token    令牌
     * @param username 用户
     * @return 是否有效
     */
    public Boolean validateToken(String token, String username) {
        if (ObjectUtil.isEmpty(token)) {
            return false;
        }
        String tokenUsername = getUsernameFromToken(token);
        String secret = getTokenSecret();
        boolean isValidSignature = JWTUtil.verify(token, secret.getBytes());
        return (tokenUsername.equals(username) && !isTokenExpired(token) && isValidSignature);
    }

    /**
     * 校验token是否有效
     * @param token
     * @return
     */
    public Boolean validateToken(String token) {
        if (ObjectUtil.isEmpty(token)) {
            return false;
        }
        try {
            String secret = getTokenSecret();
            boolean isValidSignature = JWTUtil.verify(token, secret.getBytes());
            return (!isTokenExpired(token) && isValidSignature);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 校验refresh token是否有效
     * @param token
     * @return
     */
    public Boolean validateRefreshToken(String token) {
        if (ObjectUtil.isEmpty(token)) {
            return false;
        }
        try {
            String secret = getRefreshTokenSecret();
            boolean isValidSignature = JWTUtil.verify(token, secret.getBytes());
            return (!isTokenExpired(token) && isValidSignature);
        } catch (Exception e) {
            return false;
        }
    }
}
