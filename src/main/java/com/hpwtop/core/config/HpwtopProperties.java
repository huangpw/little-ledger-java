package com.hpwtop.core.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;
import org.springframework.context.annotation.Configuration;

/**
 * hpwtop的配置
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "hpwtop")
public class HpwtopProperties {
    // 是否自动导入数据
    private Boolean initData = false;
    // token配置
    @NestedConfigurationProperty
    private TokenProperties token;
    // 文件配置
    @NestedConfigurationProperty
    private FileProperties file;
    // AI 大模型配置
    @NestedConfigurationProperty
    private AiProperties ai;
}
