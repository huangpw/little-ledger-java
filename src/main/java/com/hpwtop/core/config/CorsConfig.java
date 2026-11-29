package com.hpwtop.core.config;

import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * 跨域配置
 *
 * <p>放行 Tauri 桌面端 webview 的 origin（macOS 为 tauri://localhost，Windows/Android 为
 * http://tauri.localhost）以及本地前端开发服务器，供 SecurityFilterChain 中的 .cors() 使用。
 */
@Configuration
public class CorsConfig {

    /** 允许的来源 */
    private static final List<String> ALLOWED_ORIGINS =
            List.of(
                    "tauri://localhost",
                    "http://tauri.localhost",
                    "asset://localhost",
                    "http://localhost:9000");

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(ALLOWED_ORIGINS);
        configuration.setAllowedMethods(List.of("*"));
        configuration.setAllowedHeaders(List.of("*"));
        // 预检请求缓存 1 小时，减少 OPTIONS 请求
        configuration.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
