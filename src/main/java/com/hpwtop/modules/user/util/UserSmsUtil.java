package com.hpwtop.modules.user.util;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.hpwtop.core.cache.HpwtopCache;
import com.hpwtop.core.exception.HpwtopPreconditions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * UserSmsUtil - 用户短信工具类
 * 该类用于发送短信验证码。
 */
@RequiredArgsConstructor
@Slf4j
@Component
public class UserSmsUtil {

    /**
     * 短信发送场景枚举
     */
    public enum SendSceneEnum {
        ALL,
    }

    private static final int CODE_LENGTH = 6;
    private static final int EXPIRE_MINUTES = 10;
    private static final int COOLDOWN_SECONDS = 60;
    private static final java.security.SecureRandom SECURE_RANDOM = new java.security.SecureRandom();

    private final com.hpwtop.core.notify.SmsNotifyService smsNotifyService;

    private final HpwtopCache hpwtopCache;

    /**
     * 发送6位数字短信验证码（100000-999999，无前导0，带60秒防刷冷却）
     *
     * @param phone 手机号
     * @return 发送的验证码
     */
    public String sendVerifyCode(String phone, SendSceneEnum sendSceneEnum) {
        String normalizedPhone = phone == null ? "" : phone.trim();
        HpwtopPreconditions.check(!normalizedPhone.matches("^1[3-9]\\d{9}$"), "请输入有效的11位手机号");

        String cooldownKey = sendSceneEnum.name() + "_sms_cooldown:" + normalizedPhone;
        boolean acquired = hpwtopCache.putIfAbsent(cooldownKey, "1", COOLDOWN_SECONDS);
        HpwtopPreconditions.check(!acquired, "验证码发送过于频繁，请60秒后再试");

        String verifyCode = String.valueOf(SECURE_RANDOM.nextInt(900000) + 100000);
        try {
            send(normalizedPhone, verifyCode);
        } catch (RuntimeException ex) {
            // 发送失败时释放冷却键，允许用户立即重试
            hpwtopCache.del(cooldownKey);
            throw ex;
        }
        hpwtopCache.set(sendSceneEnum.name() + "_sms:" + normalizedPhone, verifyCode, 60L * EXPIRE_MINUTES);
        log.info("App短信验证码已发送 phone={} scene={}", normalizedPhone, sendSceneEnum.name());
        return verifyCode;
    }

    /**
     * 检查验证码
     * @param phone 手机号
     * @param code 验证码
     */
    public void checkVerifyCode(String phone, String code, SendSceneEnum sendSceneEnum) {
        String normalizedPhone = phone == null ? "" : phone.trim();
        String normalizedCode = code == null ? "" : code.trim();
        String key = sendSceneEnum.name() + "_sms:" + normalizedPhone;
        String cacheCode = hpwtopCache.get(key, String.class);
        boolean flag = StrUtil.isNotEmpty(normalizedCode) && normalizedCode.equals(cacheCode);
        if (flag) {
            // 验证通过后立即作废验证码
            hpwtopCache.del(key);
        }
        HpwtopPreconditions.check(!flag, "验证码错误或已过期");
    }

    /**
     * 发送短信
     *
     * @param phone 手机号
     * @param code 验证码
     */
    public void send(String phone, String code) {
        smsNotifyService.sendVerificationCode(phone, code, EXPIRE_MINUTES);
    }
}
