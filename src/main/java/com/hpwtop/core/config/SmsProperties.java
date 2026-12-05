package com.hpwtop.core.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 短信验证码配置属性（hpwtop.sms）
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "hpwtop.sms")
public class SmsProperties {
    /** 是否启用真实短信通道发送（关闭时拒绝发送） */
    private boolean enabled = true;

    /** 短信模板中的应用名称参数（如：拾账记） */
    private String appName = "拾账记";

    /** 历史配置兼容字段，注册接口不返回验证码 */
    private boolean debugReturnCode = false;

    /** Spug 推送助手配置 */
    private SpugConfig spug = new SpugConfig();

    @Data
    public static class SpugConfig {
        /**
         * Spug 调用地址，同时兼容：
         * 1) https://push.spug.cc/send/<TEMPLATE_CODE>
         * 2) https://push.spug.cc/sms/<TEMPLATE_CODE>
         */
        private String url = "https://push.spug.cc/sms/9FeAsecGSVSIvqosc12RSw";

        /** HTTP 请求超时时间（毫秒） */
        private int timeoutMillis = 10000;
    }
}
