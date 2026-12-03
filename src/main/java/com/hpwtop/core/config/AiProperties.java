package com.hpwtop.core.config;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * AI 大模型配置属性（hpwtop.ai）
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "hpwtop.ai")
public class AiProperties {
    /**
     * 默认模型提供方（如 deepseek）
     */
    private String defaultProvider = "deepseek";

    /**
     * DeepSeek 模型配置
     */
    private ProviderConfig deepseek = new ProviderConfig();

    /**
     * 其他可扩展的模型提供方配置（hpwtop.ai.providers.<name>.*）
     */
    private Map<String, ProviderConfig> providers = new LinkedHashMap<>();

    public String resolveProviderName(String provider) {
        if (StringUtils.hasText(provider)) {
            return provider.strip().toLowerCase(Locale.ROOT);
        }
        return StringUtils.hasText(defaultProvider)
            ? defaultProvider.strip().toLowerCase(Locale.ROOT)
            : "deepseek";
    }

    public ProviderConfig resolveProvider(String provider) {
        String name = resolveProviderName(provider);
        if ("deepseek".equals(name)) {
            return deepseek;
        }
        if (providers != null && providers.containsKey(name)) {
            return providers.get(name);
        }
        return null;
    }

    @Data
    public static class ProviderConfig {
        /**
         * API 基础地址（如 https://api.deepseek.com）
         */
        private String baseUrl;

        /**
         * 默认模型名称（如 deepseek-flash）
         */
        private String model;

        /**
         * API 密钥
         */
        private String apiKey;

        /**
         * 请求超时时间（秒）
         */
        private int timeoutSeconds = 60;
    }
}
