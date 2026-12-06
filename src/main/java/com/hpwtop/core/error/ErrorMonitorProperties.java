package com.hpwtop.core.error;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 后端异常日志监听与邮件告警配置（hpwtop.error-monitor）
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "hpwtop.error-monitor")
public class ErrorMonitorProperties {

    /** 是否启用异常日志监听入库 */
    private boolean enabled = true;

    /** 是否启用异常邮件告警 */
    private boolean mailEnabled = true;

    /** 告警收件邮箱（支持多个，逗号分隔；留空时自动回退使用 spring.mail.username） */
    private String toAddress = "";

    /** 同类异常（相同指纹）邮件冷却时间（分钟），冷却期内只入库不重复发邮件 */
    private int cooldownMinutes = 10;

    /** 入库堆栈最大字符数 */
    private int maxStackTraceLength = 8000;

    /** 忽略的 Logger 前缀（防止告警组件自身报错导致死循环） */
    private List<String> ignoreLoggerPrefixes = new ArrayList<>(List.of(
        "com.hpwtop.core.error",
        "com.hpwtop.core.notify"
    ));
}
