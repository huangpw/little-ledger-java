package com.hpwtop.modules.base.service.sys.impl;

import cn.hutool.captcha.CaptchaUtil;
import cn.hutool.captcha.GifCaptcha;
import cn.hutool.captcha.generator.RandomGenerator;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.MD5;
import cn.hutool.jwt.JWT;
import com.hpwtop.core.cache.HpwtopCache;
import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.exception.HpwtopPreconditions;
import com.hpwtop.core.notify.SmsNotifyService;
import com.hpwtop.core.security.jwt.JwtTokenUtil;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.base.dto.sys.BaseSysLoginDto;
import com.hpwtop.modules.base.dto.sys.BaseSysRegisterDto;
import com.hpwtop.modules.base.entity.sys.BaseSysUserEntity;
import com.hpwtop.modules.base.mapper.sys.BaseSysUserMapper;
import com.hpwtop.modules.base.service.sys.BaseSysLoginService;
import com.hpwtop.modules.base.service.sys.BaseSysPermsService;
import com.hpwtop.modules.ledger.service.LedgerUserInitService;
import com.mybatisflex.core.query.QueryWrapper;
import java.awt.Color;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class BaseSysLoginServiceImpl implements BaseSysLoginService {

	private static final long DEFAULT_GUEST_DEPARTMENT_ID = 13L;
	private static final long DEFAULT_GUEST_ROLE_ID = 2L;
	private static final String REGISTER_SMS_KEY_PREFIX = "verify:register:sms:";
	private static final String REGISTER_SMS_COOLDOWN_PREFIX = "verify:register:sms:cooldown:";
	private static final int REGISTER_SMS_EXPIRE_SECONDS = 300;
	private static final int REGISTER_SMS_COOLDOWN_SECONDS = 60;
	private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
	private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
	private static final Pattern PASSWORD_LETTER_PATTERN = Pattern.compile("[A-Za-z]");
	private static final Pattern PASSWORD_DIGIT_PATTERN = Pattern.compile("\\d");

	private final HpwtopCache hpwtopCache;

	private final AuthenticationManager authenticationManager;

	private final JwtTokenUtil jwtTokenUtil;

	private final BaseSysUserMapper baseSysUserMapper;

	private final BaseSysPermsService baseSysPermsService;

	private final LedgerUserInitService ledgerUserInitService;

	private final SmsNotifyService smsNotifyService;


	@Override
	public Object captcha(UserTypeEnum userTypeEnum, String type, Integer width, Integer height) {
		// 1、生成验证码 2、生成对应的ID并设置在缓存中，验证码过期时间30分钟；
		Map<String, Object> result = new HashMap<>();
		String captchaId = StrUtil.uuid();
		result.put("captchaId", captchaId);
		GifCaptcha gifCaptcha = CaptchaUtil.createGifCaptcha(width, height);
		if (ObjUtil.equals(userTypeEnum, UserTypeEnum.APP)) {
			gifCaptcha.setGenerator(new RandomGenerator("0123456789", 4));
		} else {
			gifCaptcha.setGenerator(new RandomGenerator(4));
		}
		gifCaptcha.setBackground(new Color(248, 248, 248));
		gifCaptcha.setMaxColor(60);
		gifCaptcha.setMinColor(55);
		result.put("data", "data:image/png;base64," + gifCaptcha.getImageBase64());
		hpwtopCache.set("verify:img:" + captchaId, gifCaptcha.getCode(), 1800);
		return result;
	}

	@Override
	public void captchaCheck(String captchaId, String code) {
		String key = "verify:img:" + captchaId;
		String verifyCode = hpwtopCache.get(key,
			String.class);
		boolean flag = StrUtil.isNotEmpty(verifyCode)
			&& verifyCode.equalsIgnoreCase(code);
		if (!flag) {
			hpwtopCache.del(key);
			HpwtopPreconditions.alwaysThrow("验证码不正确");
		}
	}

	@Override
	public Object login(BaseSysLoginDto baseSysLoginDto) {
		// 1、检查验证码是否正确 2、执行登录操作
		captchaCheck(baseSysLoginDto.getCaptchaId(), baseSysLoginDto.getVerifyCode());
		UsernamePasswordAuthenticationToken upToken =
			new UsernamePasswordAuthenticationToken(
				baseSysLoginDto.getUsername(), baseSysLoginDto.getPassword());
		Authentication authentication = authenticationManager.authenticate(upToken);
		SecurityContextHolder.getContext().setAuthentication(authentication);
		// 查询用户信息并生成token
		BaseSysUserEntity baseSysUserEntity =
			baseSysUserMapper.selectOneByQuery(
				QueryWrapper.create()
					.eq(BaseSysUserEntity::getUsername, baseSysLoginDto.getUsername()));
		HpwtopPreconditions.check(
			ObjectUtil.isEmpty(baseSysUserEntity) || baseSysUserEntity.getStatus() == 0, "用户已禁用");
		Long[] roleIds = baseSysPermsService.getRoles(baseSysUserEntity);
		hpwtopCache.del("verify:img:" + baseSysLoginDto.getCaptchaId());
		return generateToken(roleIds, baseSysUserEntity, null);
	}

	@Override
	public void logout(Long adminUserId, String username) {
		HpwtopSecurityUtil.adminLogout(adminUserId, username);
	}

	@Override
	public Object refreshToken(String refreshToken) {
		HpwtopPreconditions.check(!jwtTokenUtil.validateRefreshToken(refreshToken), "错误的refreshToken");
		JWT jwt = jwtTokenUtil.getTokenInfo(refreshToken);
		HpwtopPreconditions.check(jwt == null || !(Boolean) jwt.getPayload("isRefresh"),
			"错误的refreshToken");
		BaseSysUserEntity baseSysUserEntity =
			baseSysUserMapper.selectOneById(Convert.toLong(jwt.getPayload("userId")));
		Long[] roleIds = baseSysPermsService.getRoles(baseSysUserEntity);
		return generateToken(roleIds, baseSysUserEntity, refreshToken);
	}

	@Override
	public Object sendRegisterSmsCode(String phone) {
		String normalizedPhone = phone == null ? "" : phone.trim();
		if (!PHONE_PATTERN.matcher(normalizedPhone).matches()) {
			throw new HpwtopException("请输入有效的 11 位中国大陆手机号", 400);
		}
		ensurePhoneNotRegistered(normalizedPhone);

		String cooldownKey = REGISTER_SMS_COOLDOWN_PREFIX + normalizedPhone;
        if (!hpwtopCache.putIfAbsent(cooldownKey, "1", REGISTER_SMS_COOLDOWN_SECONDS)) {
            throw new HpwtopException("发送过于频繁，请 60 秒后再试", 429);
        }
        String code = String.valueOf(new java.security.SecureRandom().nextInt(900000) + 100000);
        String requestId;
        try {
            requestId = smsNotifyService.sendVerificationCode(normalizedPhone, code, REGISTER_SMS_EXPIRE_SECONDS / 60);
        } catch (RuntimeException ex) {
            hpwtopCache.del(cooldownKey);
            throw ex;
        }
        hpwtopCache.set(REGISTER_SMS_KEY_PREFIX + normalizedPhone, code, REGISTER_SMS_EXPIRE_SECONDS);
        Dict result = Dict.create()
            .set("expireSeconds", REGISTER_SMS_EXPIRE_SECONDS)
            .set("retryAfterSeconds", REGISTER_SMS_COOLDOWN_SECONDS)
            .set("requestId", requestId);

		return result;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public Object register(BaseSysRegisterDto dto) {
		if (dto == null) {
			throw new HpwtopException("注册信息不能为空", 400);
		}
		String nickname = dto.getNickname() == null ? "" : dto.getNickname().trim();
		String phone = dto.getPhone() == null ? "" : dto.getPhone().trim();
		String smsCode = dto.getSmsCode() == null ? "" : dto.getSmsCode().trim();
		String email = dto.getEmail() == null ? "" : dto.getEmail().trim();
		String password = dto.getPassword() == null ? "" : dto.getPassword();

		if (StrUtil.isBlank(nickname) || nickname.length() > 12) {
			throw new HpwtopException("用户昵称不能为空且不能超过 12 个字符", 400);
		}
		if (!PHONE_PATTERN.matcher(phone).matches()) {
			throw new HpwtopException("请输入有效的 11 位中国大陆手机号", 400);
		}
		if (StrUtil.isBlank(smsCode) || !smsCode.matches("\\d{6}")) {
			throw new HpwtopException("请输入 6 位安全验证码", 400);
		}
		if (StrUtil.isNotBlank(email) && !EMAIL_PATTERN.matcher(email).matches()) {
			throw new HpwtopException("请输入有效的电子邮箱地址", 400);
		}
		if (password.length() < 8 || password.length() > 20
			|| !PASSWORD_LETTER_PATTERN.matcher(password).find()
			|| !PASSWORD_DIGIT_PATTERN.matcher(password).find()) {
			throw new HpwtopException("登录密码须为 8-20 位且同时包含字母与数字", 400);
		}

		// 校验短信验证码
		String cacheKey = REGISTER_SMS_KEY_PREFIX + phone;
		String cachedCode = hpwtopCache.get(cacheKey, String.class);
		if (StrUtil.isBlank(cachedCode) || !cachedCode.equals(smsCode)) {
			throw new HpwtopException("安全验证码不正确或已过期", 400);
		}

		// 校验手机号/用户名唯一
		ensurePhoneNotRegistered(phone);

		// 1. 创建系统用户：默认归属游客用户部门（ID=13）
		BaseSysUserEntity user = new BaseSysUserEntity();
		user.setDepartmentId(DEFAULT_GUEST_DEPARTMENT_ID);
		user.setUsername(phone);
		user.setPhone(phone);
		user.setName(nickname);
		user.setNickName(nickname);
		user.setEmail(StrUtil.isBlank(email) ? null : email);
		user.setPassword(MD5.create().digestHex(password));
		user.setPasswordV(1);
		user.setStatus(1);
		user.setRemark("web".equalsIgnoreCase(dto.getSource()) ? "Web端自主注册" : "移动端自主注册");
		baseSysUserMapper.insertSelective(user);

		// 2. 绑定默认角色：游客用户（ID=2）
		Long[] roleIds = new Long[] { DEFAULT_GUEST_ROLE_ID };
		baseSysPermsService.updateUserRole(user.getId(), roleIds);

		// 3. 复制系统预设账户类型与收支分类树给新用户（is_system = false，重建上下级关系）
		ledgerUserInitService.initDefaultLedgerDataForNewUser(user.getId(), user.getId());

		// 4. 清除已使用的验证码并签发登录令牌
		hpwtopCache.del(cacheKey);
		Dict tokenResult = generateToken(roleIds, user, null);
		tokenResult.set("userId", user.getId())
			.set("username", user.getUsername())
			.set("nickName", user.getNickName())
			.set("departmentId", DEFAULT_GUEST_DEPARTMENT_ID)
			.set("roleId", DEFAULT_GUEST_ROLE_ID);
		return tokenResult;
	}

	private void ensurePhoneNotRegistered(String phone) {
		long exists = baseSysUserMapper.selectCountByQuery(QueryWrapper.create()
			.where(BaseSysUserEntity::getUsername).eq(phone)
			.or(BaseSysUserEntity::getPhone).eq(phone));
		if (exists > 0) {
			throw new HpwtopException("该手机号已注册，请直接登录", 409);
		}
	}

	private Dict generateToken(Long[] roleIds, BaseSysUserEntity baseSysUserEntity, String refreshToken) {
		Dict tokenInfo =
			Dict.create()
				.set("userType", UserTypeEnum.ADMIN.name())
				.set("roleIds", roleIds)
				.set("username", baseSysUserEntity.getUsername())
				.set("userId", baseSysUserEntity.getId())
				.set("tenantId", baseSysUserEntity.getTenantId())
				.set("passwordVersion", baseSysUserEntity.getPasswordV());
		String token = jwtTokenUtil.generateToken(tokenInfo);
		if (StrUtil.isEmpty(refreshToken)) {
			refreshToken = jwtTokenUtil.generateRefreshToken(tokenInfo);
		}
		return Dict.create()
			.set("token", token)
			.set("expire", jwtTokenUtil.getExpire())
			.set("refreshToken", refreshToken)
			.set("refreshExpire", jwtTokenUtil.getRefreshExpire());
	}
}
