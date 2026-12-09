package com.hpwtop.modules.user.controller.app;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.annotation.TokenIgnore;
import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopPreconditions;
import com.hpwtop.core.request.R;
import com.hpwtop.modules.base.service.sys.BaseSysLoginService;
import com.hpwtop.modules.user.controller.app.params.CaptchaParam;
import com.hpwtop.modules.user.controller.app.params.LoginParam;
import com.hpwtop.modules.user.controller.app.params.RefreshTokenParam;
import com.hpwtop.modules.user.controller.app.params.SmsCodeParam;
import com.hpwtop.modules.user.service.UserLoginService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@RequiredArgsConstructor
@Tag(name = "用户登录", description = "用户登录")
@HpwtopRestController
public class AppUserLoginController {

    private final UserLoginService userLoginService;

    private final BaseSysLoginService baseSysLoginService;

    /**
     * 小程序登录
     */
    @TokenIgnore
    @Operation(summary = "小程序登录")
    @PostMapping("/mini")
    public R mini(@RequestBody LoginParam param) {
        String code = param.getCode();
        String encryptedData = param.getEncryptedData();
        String iv = param.getIv();
        HpwtopPreconditions.checkEmpty(code);
        HpwtopPreconditions.checkEmpty(encryptedData);
        HpwtopPreconditions.checkEmpty(iv);
        return R.ok(userLoginService.mini(code, encryptedData, iv));
    }

    /**
     * 公众号登录
     */
    @TokenIgnore
    @Operation(summary = "公众号登录")
    @PostMapping("/mp")
    public R mp(@RequestBody LoginParam param) {
        String code = param.getCode();
        HpwtopPreconditions.checkEmpty(code);
        return R.ok(userLoginService.mp(code));
    }

    /**
     * 微信APP授权登录
     */
    @TokenIgnore
    @Operation(summary = "微信APP授权登录")
    @PostMapping("/wxApp")
    public R wxApp(@RequestBody LoginParam param) {
        String code = param.getCode();
        HpwtopPreconditions.checkEmpty(code);
        return R.ok(userLoginService.wxApp(code));
    }

    /**
     * 手机号短信验证码登录
     */
    @TokenIgnore
    @Operation(summary = "手机号短信验证码登录")
    @PostMapping("/phone")
    public R phone(
        @RequestBody LoginParam param) {
        String phone = param.getPhone();
        String smsCode = param.getSmsCode();
        HpwtopPreconditions.checkEmpty(phone, "请输入手机号");
        HpwtopPreconditions.checkEmpty(smsCode, "请输入短信验证码");
        return R.ok(userLoginService.phoneVerifyCode(phone, smsCode));
    }

    /**
     * 一键手机号登录
     */
    @TokenIgnore
    @Operation(summary = "一键手机号登录")
    @PostMapping("/uniPhone")
    public R uniPhone(
        @RequestBody LoginParam param) {
        String accessToken = param.getAccess_token();
        String openid = param.getOpenid();
        String appId = param.getAppId();
        HpwtopPreconditions.checkEmpty(accessToken);
        HpwtopPreconditions.checkEmpty(openid);
        HpwtopPreconditions.checkEmpty(appId);
        return R.ok(userLoginService.uniPhone(accessToken, openid, appId));
    }

    /**
     * 绑定小程序手机号
     */
    @TokenIgnore
    @Operation(summary = "绑定小程序手机号")
    @PostMapping("/miniPhone")
    public R miniPhone(@RequestBody LoginParam param) {
        String code = param.getCode();
        String encryptedData = param.getEncryptedData();
        String iv = param.getIv();
        HpwtopPreconditions.checkEmpty(code);
        HpwtopPreconditions.checkEmpty(encryptedData);
        HpwtopPreconditions.checkEmpty(iv);
        return R.ok(userLoginService.miniPhone(code, encryptedData, iv));
    }

    /**
     * 图片验证码
     */
    @TokenIgnore
    @Operation(summary = "图片验证码")
    @GetMapping("/captcha")
    public R captcha(
        @ModelAttribute CaptchaParam param) {
        String type = param.getType();
        Integer width = param.getWidth();
        Integer height = param.getHeight();

        HpwtopPreconditions.checkEmpty(type);
        HpwtopPreconditions.checkEmpty(width);
        HpwtopPreconditions.checkEmpty(height);

        return R.ok(baseSysLoginService.captcha(UserTypeEnum.APP, type, width, height));
    }

    /**
     * 发送短信验证码
     */
    @TokenIgnore
    @Operation(summary = "发送短信验证码")
    @PostMapping("/smsCode")
    public R smsCode(
        @RequestBody SmsCodeParam param) {
        String phone = param.getPhone();
        String captchaId = param.getCaptchaId();
        String code = param.getCode();

        HpwtopPreconditions.checkEmpty(phone, "请输入手机号");
        return R.ok(userLoginService.smsCode(phone, captchaId, code));
    }

    /**
     * 刷新token
     */
    @TokenIgnore
    @Operation(summary = "刷新token")
    @PostMapping("/refreshToken")
    public R refreshToken(@RequestBody RefreshTokenParam param) {
        return R.ok(userLoginService.refreshToken(param.getRefreshToken()));
    }

    /**
     * 密码登录
     */
    @TokenIgnore
    @Operation(summary = "密码登录")
    @PostMapping("/password")
    public R password(
        @RequestBody LoginParam param) {
        String account = param.getPhone() != null && !param.getPhone().isBlank()
            ? param.getPhone()
            : param.getAccount();
        String password = param.getPassword();

        HpwtopPreconditions.checkEmpty(account, "请输入账号");
        HpwtopPreconditions.checkEmpty(password, "请输入登录密码");
        return R.ok(userLoginService.password(account, password));
    }

    /**
     * 退出登录（撤销当前永久 token）
     */
    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    public R logout(HttpServletRequest request) {
        String authToken = request.getHeader("Authorization");
        userLoginService.logout(authToken);
        return R.ok();
    }

    /**
     * 发送注册短信验证码
     */
    @TokenIgnore
    @Operation(summary = "发送注册短信验证码")
    @PostMapping("/registerSmsCode")
    public R registerSmsCode(@RequestBody SmsCodeParam param) {
        String phone = param == null ? null : param.getPhone();
        HpwtopPreconditions.checkEmpty(phone, "请输入手机号");
        return R.ok(userLoginService.sendRegisterSmsCode(phone));
    }

    /**
     * 移动端用户注册（注册成功直接签发永久 token）
     */
    @TokenIgnore
    @Operation(summary = "移动端用户注册")
    @PostMapping("/register")
    public R register(@RequestBody com.hpwtop.modules.base.dto.sys.BaseSysRegisterDto dto) {
        return R.ok(userLoginService.register(dto));
    }

    /**
     * 发送找回密码验证码（支持手机号短信或绑定邮箱）
     */
    @TokenIgnore
    @Operation(summary = "发送找回密码验证码")
    @PostMapping("/resetCode")
    public R resetCode(@RequestBody LoginParam param) {
        return R.ok(userLoginService.sendResetCode(
            param == null ? null : param.getMode(),
            param == null ? null : param.getPhone(),
            param == null ? null : param.getEmail()
        ));
    }

    /**
     * 重置登录密码并登录（成功后直接签发永久 token）
     */
    @TokenIgnore
    @Operation(summary = "重置登录密码并登录")
    @PostMapping("/resetPassword")
    public R resetPassword(@RequestBody LoginParam param) {
        HpwtopPreconditions.checkEmpty(param, "请求参数不能为空");
        String code = param.getSmsCode() != null && !param.getSmsCode().isBlank()
            ? param.getSmsCode()
            : param.getCode();
        String newPassword = param.getNewPassword() != null && !param.getNewPassword().isBlank()
            ? param.getNewPassword()
            : param.getPassword();
        return R.ok(userLoginService.resetPassword(
            param.getMode(),
            param.getPhone(),
            param.getEmail(),
            code,
            newPassword
        ));
    }
}
