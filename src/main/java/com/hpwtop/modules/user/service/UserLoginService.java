package com.hpwtop.modules.user.service;

import com.hpwtop.modules.base.dto.sys.BaseSysRegisterDto;

/**
 * 用户登录
 */
public interface UserLoginService {

    /**
     * 发送短信验证码
     * @param phone 手机号
     * @param captchaId 图形验证码ID（可选）
     * @param code 图形验证码（可选）
     * @return 发送结果（有效期与冷却时间）
     */
    Object smsCode(String phone, String captchaId, String code);

    /**
     * 手机号验证码登录
     * @param phone
     * @param smsCode
     */
    Object phoneVerifyCode(String phone, String smsCode);


    /**
     * 刷新token
     *
     * @param refreshToken 刷新token
     * @return 新的token
     */
    Object refreshToken(String refreshToken);
    /**
     * 小程序登录
     */
    Object mini(String code, String encryptedData, String iv);
    /**
     * 公众号登录
     */
    Object mp(String code);
    /**
     * 微信APP授权登录
     */
    Object wxApp(String code);

    /**
     * 一键手机号登录
     */
    Object uniPhone(String accessToken, String openid, String appId);
    /**
     * 绑定小程序手机号
     */
    Object miniPhone(String code, String encryptedData, String iv);

    /**
     * 密码登录
     */
    Object password(String phone, String password);

    /**
     * 退出登录（撤销当前永久 token）
     */
    void logout(String authToken);

    /**
     * 发送注册短信验证码
     */
    Object sendRegisterSmsCode(String phone);

    /**
     * 移动端用户注册（注册成功直接签发永久 token）
     */
    Object register(BaseSysRegisterDto dto);

    /**
     * 发送找回密码验证码（支持手机号短信或绑定邮箱）
     */
    Object sendResetCode(String mode, String phone, String email);

    /**
     * 重置登录密码并登录（成功后直接签发永久 token）
     */
    Object resetPassword(String mode, String phone, String email, String code, String newPassword);
}
