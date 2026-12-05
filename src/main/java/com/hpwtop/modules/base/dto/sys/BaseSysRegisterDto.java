package com.hpwtop.modules.base.dto.sys;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 新用户自主注册入参
 */
@Data
public class BaseSysRegisterDto {
    @Schema(description = "用户昵称（1-12字）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String nickname;

    @Schema(description = "11位手机号码（同时作为登录账号）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String phone;

    @Schema(description = "6位短信验证码", requiredMode = Schema.RequiredMode.REQUIRED)
    private String smsCode;

    @Schema(description = "备用电子邮箱（选填）")
    private String email;

    @Schema(description = "登录密码（8-20位，包含字母与数字）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String password;

    @Schema(description = "注册来源（web/app，选填）")
    private String source;
}
