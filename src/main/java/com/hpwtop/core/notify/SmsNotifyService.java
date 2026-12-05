package com.hpwtop.core.notify;

/**
 * 短信验证码发送服务
 */
public interface SmsNotifyService {
    /**
     * 发送短信验证码
     *
     * @param phone         11 位接收手机号
     * @param code          验证码内容
     * @param expireMinutes 有效分钟数
     * @return 第三方平台返回的请求 ID（未启用通道时抛出异常）
     */
    String sendVerificationCode(String phone, String code, int expireMinutes);
}
