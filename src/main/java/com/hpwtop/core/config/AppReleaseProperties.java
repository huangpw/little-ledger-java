package com.hpwtop.core.config;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 桌面端与客户端版本发布配置（hpwtop.release）
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "hpwtop.release")
public class AppReleaseProperties {
    /** 应用名称 */
    private String appName = "拾账记";

    /** 应用标语 */
    private String slogan = "轻盈、智能、可信赖的新一代多端记账与心愿管理桌面应用";

    /** 最新版本号（遵循 SemVer，如 1.0.0 / 1.0.1） */
    private String version = "1.0.1";

    /** 发布日期 */
    private String releaseDate = "2026-12-05";

    /** 是否强制升级 */
    private boolean forceUpdate = false;

    /** 本次版本更新说明 */
    private List<String> notes = new ArrayList<>(List.of(
        "全新 Tauri 2 原生桌面端，支持跟随系统浅色/深色主题与标题栏自适应",
        "新增 AI 识图记账与商品链接一键智能识别解析，自动补全心愿信息与比价",
        "升级多账本协同与全链路数据权限隔离，支持个人账本与家庭账本灵活管理",
        "支持桌面端自动检查新版本与一键直达官方下载中心"
    ));

    /** 各平台安装包配置（Windows / macOS / iOS / Android） */
    private List<PlatformPackage> platforms = new ArrayList<>(List.of(
        PlatformPackage.of(
            "macos-arm64",
            "macOS (Apple Silicon)",
            "适用于 M1 / M2 / M3 / M4 芯片 Mac，原生 Tauri 桌面端",
            ".dmg",
            "18.6 MB",
            "/download/files/little-ledger-1.0.1-aarch64.dmg",
            "recommended"
        ),
        PlatformPackage.of(
            "macos-x64",
            "macOS (Intel)",
            "适用于 Intel 处理器 Mac，原生 Tauri 桌面端",
            ".dmg",
            "19.4 MB",
            "/download/files/little-ledger-1.0.1-x64.dmg",
            ""
        ),
        PlatformPackage.of(
            "windows-x64",
            "Windows (64位)",
            "适用于 Windows 10 / 11 (x64)，安装即用",
            ".exe / .msi",
            "16.8 MB",
            "/download/files/little-ledger-1.0.1-x64-setup.exe",
            "desktop"
        ),
        PlatformPackage.of(
            "ios",
            "iOS 客户端",
            "适用于 iPhone / iPad (iOS 14+)，支持 TestFlight 与 App Store",
            "App Store / .ipa",
            "26.4 MB",
            "/download/files/little-ledger-1.0.1-ios.ipa",
            "mobile"
        ),
        PlatformPackage.of(
            "android",
            "Android 安卓客户端",
            "适用于 Android 9.0 及以上手机与平板，直接安装 APK",
            ".apk",
            "24.8 MB",
            "/download/files/little-ledger-1.0.1-android.apk",
            "mobile"
        )
    ));

    @Data
    public static class PlatformPackage {
        /** 平台标识（macos-arm64 / macos-x64 / windows-x64 / linux-x64） */
        private String key;
        /** 展示名称 */
        private String name;
        /** 适用环境说明 */
        private String desc;
        /** 安装包格式 */
        private String format;
        /** 文件大小展示 */
        private String size;
        /** 下载地址（支持相对路径或完整 COS/CDN URL） */
        private String url;
        /** 标签（如 recommended） */
        private String badge;
        /** 可选 SHA256 校验值 */
        private String sha256;

        public static PlatformPackage of(
            String key, String name, String desc, String format, String size, String url, String badge
        ) {
            PlatformPackage pkg = new PlatformPackage();
            pkg.setKey(key);
            pkg.setName(name);
            pkg.setDesc(desc);
            pkg.setFormat(format);
            pkg.setSize(size);
            pkg.setUrl(url);
            pkg.setBadge(badge);
            return pkg;
        }
    }
}
