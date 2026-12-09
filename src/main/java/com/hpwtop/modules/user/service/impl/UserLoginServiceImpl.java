package com.hpwtop.modules.user.service.impl;

import cn.binarywang.wx.miniapp.bean.WxMaPhoneNumberInfo;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.MD5;
import cn.hutool.jwt.JWT;
import com.hpwtop.core.cache.HpwtopCache;
import com.hpwtop.core.config.SmsProperties;
import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopPreconditions;
import com.hpwtop.core.notify.MailNotifyService;
import com.hpwtop.core.notify.SmsNotifyService;
import com.hpwtop.core.security.JwtAuthenticationTokenFilter;
import com.hpwtop.core.security.jwt.JwtTokenUtil;
import com.hpwtop.core.security.jwt.JwtUser;
import com.hpwtop.core.util.EntityUtils;
import com.hpwtop.modules.base.dto.sys.BaseSysRegisterDto;
import com.hpwtop.modules.base.entity.sys.BaseSysUserEntity;
import com.hpwtop.modules.base.mapper.sys.BaseSysUserMapper;
import com.hpwtop.modules.base.service.sys.BaseSysLoginService;
import com.hpwtop.modules.base.service.sys.BaseSysPermsService;
import com.hpwtop.modules.ledger.service.LedgerUserInitService;
import com.hpwtop.modules.user.entity.UserInfoEntity;
import com.hpwtop.modules.user.entity.UserWxEntity;
import com.hpwtop.modules.user.proxy.WxProxy;
import com.hpwtop.modules.user.service.UserInfoService;
import com.hpwtop.modules.user.service.UserLoginService;
import com.hpwtop.modules.user.service.UserWxService;
import com.hpwtop.modules.user.util.UserSmsUtil;
import com.hpwtop.modules.user.util.UserSmsUtil.SendSceneEnum;
import com.mybatisflex.core.query.QueryWrapper;
import java.security.SecureRandom;
import java.util.List;
import lombok.RequiredArgsConstructor;
import me.chanjar.weixin.common.error.WxErrorException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
@Service
public class UserLoginServiceImpl implements UserLoginService {

    private static final long DEFAULT_GUEST_DEPARTMENT_ID = 13L;
    private static final long DEFAULT_GUEST_ROLE_ID = 2L;
    private static final int RESET_EXPIRE_MINUTES = 10;
    private static final int RESET_COOLDOWN_SECONDS = 60;
    private static final String RESET_PHONE_CODE_PREFIX = "verify:reset:phone:";
    private static final String RESET_PHONE_COOLDOWN_PREFIX = "verify:reset:phone:cooldown:";
    private static final String RESET_EMAIL_CODE_PREFIX = "verify:reset:email:";
    private static final String RESET_EMAIL_COOLDOWN_PREFIX = "verify:reset:email:cooldown:";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final HpwtopCache hpwtopCache;

    private final JwtTokenUtil jwtTokenUtil;

    private final UserInfoService userInfoService;

    private final UserSmsUtil userSmsUtil;

    private final SmsNotifyService smsNotifyService;

    private final MailNotifyService mailNotifyService;

    private final BaseSysLoginService baseSysLoginService;

    private final BaseSysUserMapper baseSysUserMapper;

    private final BaseSysPermsService baseSysPermsService;

    private final LedgerUserInitService ledgerUserInitService;

    private final UserWxService userWxService;

    private final WxProxy wxProxy;

    private final SmsProperties smsProperties;

    private final static List<GrantedAuthority> authority =
        List.of(new SimpleGrantedAuthority("ROLE_" + UserTypeEnum.APP.name()));

    @Override
    public Object smsCode(String phone, String captchaId, String code) {
        String normalizedPhone = phone == null ? "" : phone.trim();
        HpwtopPreconditions.checkEmpty(normalizedPhone, "请输入手机号");
        // 若传入图形验证码则进行校验，移动端直接短信登录时可省略图形验证码
        if (StrUtil.isNotBlank(captchaId) || StrUtil.isNotBlank(code)) {
            HpwtopPreconditions.checkEmpty(captchaId, "请输入图形验证码");
            HpwtopPreconditions.checkEmpty(code, "请输入图形验证码");
            baseSysLoginService.captchaCheck(captchaId, code);
            hpwtopCache.del("verify:img:" + captchaId);
        }
        String sentCode = userSmsUtil.sendVerifyCode(normalizedPhone, SendSceneEnum.ALL);
        Dict result = Dict.create()
            .set("expireSeconds", 600)
            .set("cooldownSeconds", 60);
        if (smsProperties.isDebugReturnCode()) {
            result.set("debugCode", sentCode);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Object phoneVerifyCode(String phone, String smsCode) {
        String normalizedPhone = phone == null ? "" : phone.trim();
        String normalizedCode = smsCode == null ? "" : smsCode.trim();
        HpwtopPreconditions.check(!normalizedPhone.matches("^1[3-9]\\d{9}$"), "请输入有效的11位手机号");
        HpwtopPreconditions.checkEmpty(normalizedCode, "请输入短信验证码");
        // 校验短信验证码，不通过直接抛异常
        userSmsUtil.checkVerifyCode(normalizedPhone, normalizedCode, SendSceneEnum.ALL);
        return generateTokenByPhone(normalizedPhone);
    }

    @Override
    public Object refreshToken(String refreshToken) {
        HpwtopPreconditions.check(!jwtTokenUtil.validateRefreshToken(refreshToken), "错误的refreshToken");
        JWT jwt = jwtTokenUtil.getTokenInfo(refreshToken);
        HpwtopPreconditions.check(jwt == null || !(Boolean) jwt.getPayload("isRefresh"),
            "错误的refreshToken");
        Long userId = Convert.toLong(jwt.getPayload("userId"));
        return generateToken(userId, refreshToken);
    }

    @Override
    public Object mini(String code, String encryptedData, String iv) {
        UserWxEntity userWxEntity = userWxService.getMiniUserInfo(code, encryptedData, iv);
        return wxLoginToken(userWxEntity);
    }

    private Object wxLoginToken(UserWxEntity userWxEntity) {
        String unionId = ObjUtil.isNotEmpty(userWxEntity.getUnionid()) ? userWxEntity.getUnionid()
            : userWxEntity.getOpenid();
        UserInfoEntity userInfoEntity = userInfoService.getOne(
            QueryWrapper.create().eq(UserInfoEntity::getUnionid, unionId));
        if (ObjUtil.isEmpty(userInfoEntity)) {
            userInfoEntity = new UserInfoEntity();
            userInfoEntity.setNickName(ObjUtil.isNotEmpty(userWxEntity.getNickName()) ? userWxEntity.getNickName() : generateRandomNickname());
            userInfoEntity.setGender(userWxEntity.getGender());
            userInfoEntity.setAvatarUrl(userWxEntity.getAvatarUrl());
            userInfoEntity.setUnionid(unionId);
            userInfoEntity.setStatus(1);
            userInfoEntity.save();
        }
        return generateToken(userInfoEntity, null);
    }

    @Override
    public Object mp(String code) {
        return null;
    }

    @Override
    public Object wxApp(String code) {
        return null;
    }

    @Override
    public Object uniPhone(String accessToken, String openid, String appId) {
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Object miniPhone(String code, String encryptedData, String iv) {
        try {
            WxMaPhoneNumberInfo phoneNumber = wxProxy.getPhoneNumber(code);
            HpwtopPreconditions.checkEmpty(phoneNumber, "微信登录失败");
            return generateTokenByPhone(phoneNumber.getPhoneNumber());
        } catch (WxErrorException e) {
            HpwtopPreconditions.alwaysThrow(e.getMessage(), e);
        }
        HpwtopPreconditions.alwaysThrow("微信登录失败");
        return null;
    }

    @Override
    public Object password(String phone, String password) {
        String normalizedAccount = phone == null ? "" : phone.trim();
        HpwtopPreconditions.checkEmpty(normalizedAccount, "请输入账号");
        HpwtopPreconditions.checkEmpty(password, "请输入登录密码");

        String encrypted = MD5.create().digestHex(password);

        // 优先查询与 PC 端统一的系统用户表 base_sys_user（支持手机号 / 用户名 / 绑定邮箱）
        BaseSysUserEntity sysUser = baseSysUserMapper.selectOneByQuery(
            QueryWrapper.create()
                .where(BaseSysUserEntity::getPhone).eq(normalizedAccount)
                .or(BaseSysUserEntity::getUsername).eq(normalizedAccount)
                .or(BaseSysUserEntity::getEmail).eq(normalizedAccount)
        );
        if (sysUser != null) {
            HpwtopPreconditions.check(!ObjUtil.equals(sysUser.getStatus(), 1), "账号已被禁用或已注销");
            HpwtopPreconditions.check(StrUtil.isBlank(sysUser.getPassword()),
                "该账号暂未设置登录密码，请使用短信验证码登录");
            if (!encrypted.equalsIgnoreCase(sysUser.getPassword())) {
                HpwtopPreconditions.alwaysThrow("账号或密码错误");
            }
            return generateSysUserToken(sysUser, null);
        }

        // 兼容历史 user_info 表账号
        UserInfoEntity userInfoEntity = userInfoService.getOne(
            QueryWrapper.create().eq(UserInfoEntity::getPhone, normalizedAccount));
        HpwtopPreconditions.checkEmpty(userInfoEntity, "账号或密码错误");
        HpwtopPreconditions.check(!ObjUtil.equals(userInfoEntity.getStatus(), 1), "账号已被禁用或已注销");
        HpwtopPreconditions.check(StrUtil.isBlank(userInfoEntity.getPassword()),
            "该账号暂未设置登录密码，请使用短信验证码登录");
        if (!encrypted.equalsIgnoreCase(userInfoEntity.getPassword())) {
            HpwtopPreconditions.alwaysThrow("账号或密码错误");
        }
        return generateToken(userInfoEntity, null);
    }

    @Override
    public void logout(String authToken) {
        String normalized = jwtTokenUtil.normalizeToken(authToken);
        if (StrUtil.isBlank(normalized)) {
            return;
        }
        try {
            JWT jwt = jwtTokenUtil.getTokenInfo(normalized);
            String jti = Convert.toStr(jwt.getPayload("jti"));
            if (StrUtil.isNotBlank(jti)) {
                // 永久拉黑当前 token，确保退出后立即失效
                hpwtopCache.set(JwtAuthenticationTokenFilter.APP_TOKEN_REVOKED_PREFIX + jti, "1");
            }
            Object userIdObj = jwt.getPayload("userId");
            if (userIdObj != null && StrUtil.isBlank(jti)) {
                // 兼容历史无 jti 令牌
                hpwtopCache.del("app:userDetails:" + userIdObj);
            }
        } catch (Exception ignored) {
            // 忽略无效 token
        }
    }

    @Override
    public Object sendRegisterSmsCode(String phone) {
        return baseSysLoginService.sendRegisterSmsCode(phone);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Object register(BaseSysRegisterDto dto) {
        HpwtopPreconditions.checkEmpty(dto, "注册信息不能为空");
        if (StrUtil.isBlank(dto.getSource())) {
            dto.setSource("app");
        }
        baseSysLoginService.register(dto);
        String normalizedPhone = dto.getPhone() == null ? "" : dto.getPhone().trim();
        BaseSysUserEntity sysUser = baseSysUserMapper.selectOneByQuery(
            QueryWrapper.create()
                .where(BaseSysUserEntity::getPhone).eq(normalizedPhone)
                .or(BaseSysUserEntity::getUsername).eq(normalizedPhone)
        );
        HpwtopPreconditions.checkEmpty(sysUser, "注册成功但未找到用户信息，请重新登录");
        return generateSysUserToken(sysUser, null);
    }

    @Override
    public Object sendResetCode(String mode, String phone, String email) {
        boolean isEmail = "email".equalsIgnoreCase(StrUtil.trim(mode))
            || (StrUtil.isBlank(phone) && StrUtil.isNotBlank(email));

        String verifyCode = String.valueOf(SECURE_RANDOM.nextInt(900000) + 100000);
        if (isEmail) {
            String rawEmail = email == null ? "" : email.trim();
            String normalizedEmail = rawEmail.toLowerCase();
            HpwtopPreconditions.check(!normalizedEmail.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"),
                "请输入正确的绑定邮箱");
            BaseSysUserEntity sysUser = baseSysUserMapper.selectOneByQuery(
                QueryWrapper.create()
                    .where(BaseSysUserEntity::getEmail).eq(rawEmail)
                    .or(BaseSysUserEntity::getEmail).eq(normalizedEmail)
            );
            HpwtopPreconditions.checkEmpty(sysUser, "该邮箱尚未绑定任何账号");
            HpwtopPreconditions.check(!ObjUtil.equals(sysUser.getStatus(), 1), "账号已被禁用或已注销");

            String cooldownKey = RESET_EMAIL_COOLDOWN_PREFIX + normalizedEmail;
            boolean acquired = hpwtopCache.putIfAbsent(cooldownKey, "1", RESET_COOLDOWN_SECONDS);
            HpwtopPreconditions.check(!acquired, "验证码发送过于频繁，请60秒后再试");
            try {
                mailNotifyService.sendVerificationCode(rawEmail, verifyCode, RESET_EXPIRE_MINUTES, "找回密码");
            } catch (RuntimeException ex) {
                hpwtopCache.del(cooldownKey);
                throw ex;
            }
            hpwtopCache.set(RESET_EMAIL_CODE_PREFIX + normalizedEmail, verifyCode, 60L * RESET_EXPIRE_MINUTES);
        } else {
            String normalizedPhone = phone == null ? "" : phone.trim();
            HpwtopPreconditions.check(!normalizedPhone.matches("^1[3-9]\\d{9}$"),
                "请输入有效的11位手机号");
            BaseSysUserEntity sysUser = baseSysUserMapper.selectOneByQuery(
                QueryWrapper.create()
                    .where(BaseSysUserEntity::getPhone).eq(normalizedPhone)
                    .or(BaseSysUserEntity::getUsername).eq(normalizedPhone)
            );
            HpwtopPreconditions.checkEmpty(sysUser, "该手机号尚未注册");
            HpwtopPreconditions.check(!ObjUtil.equals(sysUser.getStatus(), 1), "账号已被禁用或已注销");

            String cooldownKey = RESET_PHONE_COOLDOWN_PREFIX + normalizedPhone;
            boolean acquired = hpwtopCache.putIfAbsent(cooldownKey, "1", RESET_COOLDOWN_SECONDS);
            HpwtopPreconditions.check(!acquired, "验证码发送过于频繁，请60秒后再试");
            try {
                smsNotifyService.sendVerificationCode(normalizedPhone, verifyCode, RESET_EXPIRE_MINUTES);
            } catch (RuntimeException ex) {
                hpwtopCache.del(cooldownKey);
                throw ex;
            }
            hpwtopCache.set(RESET_PHONE_CODE_PREFIX + normalizedPhone, verifyCode, 60L * RESET_EXPIRE_MINUTES);
        }

        Dict result = Dict.create()
            .set("expireSeconds", 60 * RESET_EXPIRE_MINUTES)
            .set("cooldownSeconds", RESET_COOLDOWN_SECONDS);
        if (smsProperties.isDebugReturnCode()) {
            result.set("debugCode", verifyCode);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Object resetPassword(String mode, String phone, String email, String code, String newPassword) {
        String normalizedCode = code == null ? "" : code.trim();
        HpwtopPreconditions.check(!normalizedCode.matches("^\\d{6}$"), "请输入6位数字验证码");
        HpwtopPreconditions.check(
            StrUtil.isBlank(newPassword)
                || newPassword.length() < 8
                || newPassword.length() > 20
                || !newPassword.matches(".*[A-Za-z].*")
                || !newPassword.matches(".*\\d.*"),
            "新密码需为8-20位，且同时包含字母与数字"
        );

        boolean isEmail = "email".equalsIgnoreCase(StrUtil.trim(mode))
            || (StrUtil.isBlank(phone) && StrUtil.isNotBlank(email));

        BaseSysUserEntity sysUser;
        String codeKey;
        if (isEmail) {
            String rawEmail = email == null ? "" : email.trim();
            String normalizedEmail = rawEmail.toLowerCase();
            HpwtopPreconditions.check(!normalizedEmail.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"),
                "请输入正确的绑定邮箱");
            sysUser = baseSysUserMapper.selectOneByQuery(
                QueryWrapper.create()
                    .where(BaseSysUserEntity::getEmail).eq(rawEmail)
                    .or(BaseSysUserEntity::getEmail).eq(normalizedEmail)
            );
            HpwtopPreconditions.checkEmpty(sysUser, "该邮箱尚未绑定任何账号");
            codeKey = RESET_EMAIL_CODE_PREFIX + normalizedEmail;
        } else {
            String normalizedPhone = phone == null ? "" : phone.trim();
            HpwtopPreconditions.check(!normalizedPhone.matches("^1[3-9]\\d{9}$"),
                "请输入有效的11位手机号");
            sysUser = baseSysUserMapper.selectOneByQuery(
                QueryWrapper.create()
                    .where(BaseSysUserEntity::getPhone).eq(normalizedPhone)
                    .or(BaseSysUserEntity::getUsername).eq(normalizedPhone)
            );
            HpwtopPreconditions.checkEmpty(sysUser, "该手机号尚未注册");
            codeKey = RESET_PHONE_CODE_PREFIX + normalizedPhone;
        }

        HpwtopPreconditions.check(!ObjUtil.equals(sysUser.getStatus(), 1), "账号已被禁用或已注销");
        String cachedCode = hpwtopCache.get(codeKey, String.class);
        HpwtopPreconditions.check(!normalizedCode.equals(cachedCode), "验证码错误或已过期");
        hpwtopCache.del(codeKey);

        int nextVersion = (sysUser.getPasswordV() == null ? 1 : sysUser.getPasswordV()) + 1;
        sysUser.setPassword(MD5.create().digestHex(newPassword));
        sysUser.setPasswordV(nextVersion);
        baseSysUserMapper.update(sysUser);
        hpwtopCache.set("admin:passwordVersion:" + sysUser.getId(), nextVersion);

        return generateSysUserToken(sysUser, null);
    }

    /**
     * 前置已校验用户的手机号，
     * 与 PC 端统一使用 base_sys_user 账号体系，首次登录自动注册并初始化默认账本数据
     */
    private Object generateTokenByPhone(String phone) {
        BaseSysUserEntity sysUser = baseSysUserMapper.selectOneByQuery(
            QueryWrapper.create()
                .where(BaseSysUserEntity::getPhone).eq(phone)
                .or(BaseSysUserEntity::getUsername).eq(phone)
        );
        if (sysUser == null) {
            sysUser = new BaseSysUserEntity();
            sysUser.setDepartmentId(DEFAULT_GUEST_DEPARTMENT_ID);
            sysUser.setUsername(phone);
            sysUser.setPhone(phone);
            String tail = phone.length() >= 4 ? phone.substring(phone.length() - 4) : generateRandomNickname();
            String nick = "拾账用户" + tail;
            sysUser.setName(nick);
            sysUser.setNickName(nick);
            sysUser.setPassword(MD5.create().digestHex(StrUtil.uuid()));
            sysUser.setPasswordV(1);
            sysUser.setStatus(1);
            sysUser.setRemark("移动端短信登录自动注册");
            baseSysUserMapper.insertSelective(sysUser);

            Long[] roleIds = new Long[] { DEFAULT_GUEST_ROLE_ID };
            baseSysPermsService.updateUserRole(sysUser.getId(), roleIds);
            ledgerUserInitService.initDefaultLedgerDataForNewUser(sysUser.getId(), sysUser.getId());
        }
        HpwtopPreconditions.check(!ObjUtil.equals(sysUser.getStatus(), 1), "账号已被禁用或已注销");
        return generateSysUserToken(sysUser, null);
    }

    private String generateRandomNickname() {
        return RandomUtil.randomString(8);
    }

    /**
     * 生成永久有效 token（除非退出登录）
     */
    private Dict generateToken(Long userId, String refreshToken) {
        BaseSysUserEntity sysUser = baseSysUserMapper.selectOneById(userId);
        if (sysUser != null) {
            HpwtopPreconditions.check(!ObjUtil.equals(sysUser.getStatus(), 1), "账号已被禁用或已注销");
            return generateSysUserToken(sysUser, refreshToken);
        }
        UserInfoEntity userInfoEntity = userInfoService.getById(userId);
        HpwtopPreconditions.checkEmpty(userInfoEntity, "用户不存在");
        HpwtopPreconditions.check(!ObjUtil.equals(userInfoEntity.getStatus(), 1), "账号已被禁用或已注销");
        return generateToken(userInfoEntity, refreshToken);
    }

    private Dict generateSysUserToken(BaseSysUserEntity sysUser, String refreshToken) {
        Dict tokenInfo = Dict.create()
            .set("userType", UserTypeEnum.APP.name())
            .set("userId", sysUser.getId())
            .set("username", sysUser.getUsername())
            .set("tenantId", sysUser.getTenantId());
        String token = jwtTokenUtil.generatePermanentToken(tokenInfo);
        if (ObjUtil.isEmpty(refreshToken)) {
            refreshToken = jwtTokenUtil.generateRefreshToken(
                Dict.create()
                    .set("userType", UserTypeEnum.APP.name())
                    .set("userId", sysUser.getId())
            );
        }
        JwtUser jwtUser = new JwtUser(sysUser.getId(),
            authority,
            ObjUtil.equals(sysUser.getStatus(), 1));
        hpwtopCache.set("app:userDetails:" + jwtUser.getUserId(), jwtUser);
        Dict userMap = Dict.create()
            .set("id", sysUser.getId())
            .set("username", sysUser.getUsername())
            .set("nickName", StrUtil.blankToDefault(sysUser.getNickName(), sysUser.getName()))
            .set("phone", sysUser.getPhone())
            .set("email", sysUser.getEmail())
            .set("avatarUrl", sysUser.getHeadImg())
            .set("headImg", sysUser.getHeadImg())
            .set("status", sysUser.getStatus());
        return Dict.create()
            .set("token", token)
            .set("expire", 0)
            .set("permanent", true)
            .set("refreshToken", refreshToken)
            .set("refreshExpire", 0)
            .set("userInfo", userMap);
    }

    private Dict generateToken(UserInfoEntity userInfoEntity, String refreshToken) {
        Dict tokenInfo = Dict.create()
            .set("userType", UserTypeEnum.APP.name())
            .set("userId", userInfoEntity.getId());
        String token = jwtTokenUtil.generatePermanentToken(tokenInfo);
        if (ObjUtil.isEmpty(refreshToken)) {
            refreshToken = jwtTokenUtil.generateRefreshToken(
                Dict.create()
                    .set("userType", UserTypeEnum.APP.name())
                    .set("userId", userInfoEntity.getId())
            );
        }
        JwtUser jwtUser = new JwtUser(userInfoEntity.getId(),
            authority,
            ObjUtil.equals(userInfoEntity.getStatus(), 1));
        hpwtopCache.set("app:userDetails:" + jwtUser.getUserId(), jwtUser);
        return Dict.create()
            .set("token", token)
            .set("expire", 0)
            .set("permanent", true)
            .set("refreshToken", refreshToken)
            .set("refreshExpire", 0)
            .set("userInfo", EntityUtils.toMap(userInfoEntity, "password"));
    }
}
