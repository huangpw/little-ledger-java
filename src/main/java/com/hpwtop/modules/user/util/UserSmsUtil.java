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

    private final com.hpwtop.core.notify.SmsNotifyService smsNotifyService;

    private final HpwtopCache hpwtopCache;

    /**
     * 发送短信验证码
     *
     * @param phone
     */
    public void sendVerifyCode(String phone, SendSceneEnum sendSceneEnum) {
        // 随机生成4位验证码
        String verifyCode = RandomUtil.randomNumbers(4);
        send(phone, verifyCode);
        hpwtopCache.set(sendSceneEnum.name() + "_sms:" + phone, verifyCode, 60 * 10);
    }

    /**
     * 检查验证码
     * @param phone
     * @param code
     * @return
     */
    public void checkVerifyCode(String phone, String code, SendSceneEnum sendSceneEnum) {
        String key = sendSceneEnum.name() + "_sms:" + phone;
        String cacheCode = hpwtopCache.get(key, String.class);
        boolean flag = StrUtil.isNotEmpty(code) && code.equals(cacheCode);
        if (flag) {
            // 删除验证码
            hpwtopCache.del(key);
        }
        HpwtopPreconditions.check(!flag, "验证码错误");
    }

    /**
     * 发送短信
     *
     * @param phone
     * @param code
     */
    public void send(String phone, String code) {
        smsNotifyService.sendVerificationCode(phone, code, 10);
    }
}
