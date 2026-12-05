package com.hpwtop.core.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 基础电子邮箱（SMTP）发送配置属性（hpwtop.mail）
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "hpwtop.mail")
public class MailProperties {
    /** 是否启用 SMTP 邮件发送（配置好 spring.mail.* 后置为 true） */
    private boolean enabled = false;

    /** 发件人显示名称 */
    private String fromName = "拾账记";

    /** 发件人邮箱地址（留空时自动回退使用 spring.mail.username） */
    private String fromAddress;
}
