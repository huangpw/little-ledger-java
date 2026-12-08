package com.hpwtop.modules.base.controller;

import cn.hutool.core.util.StrUtil;
import com.hpwtop.core.config.AppReleaseProperties;
import com.hpwtop.core.config.AppReleaseProperties.PlatformPackage;
import com.hpwtop.core.request.R;
import com.hpwtop.modules.ledger.model.entity.LedgerAppReleaseEntity;
import com.hpwtop.modules.ledger.service.LedgerAppReleaseService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * 客户端官方下载中心单页面 & Tauri 桌面端新版本检查接口（/download/** 已在安全白名单放行）。
 * 统一从数据库 ledger_app_release 读取各平台当前最新发布版本，无数据时回退至默认配置。
 */
@Controller
@RequestMapping("/download")
@RequiredArgsConstructor
public class DownloadController {

    private final AppReleaseProperties releaseProperties;
    private final LedgerAppReleaseService appReleaseService;

    @GetMapping({"", "/"})
    public String downloadPage(Model model, HttpServletRequest request) {
        String baseUrl = resolveBaseUrl(request);
        List<LedgerAppReleaseEntity> dbReleases = appReleaseService.listPublishedLatestByPlatform();
        List<Map<String, Object>> platforms = buildPlatformViews(baseUrl, dbReleases);

        LedgerAppReleaseEntity primary = dbReleases.isEmpty() ? null : dbReleases.get(0);
        String appName = primary != null && StrUtil.isNotBlank(primary.getAppName())
            ? primary.getAppName()
            : releaseProperties.getAppName();
        String version = primary != null && StrUtil.isNotBlank(primary.getVersion())
            ? primary.getVersion()
            : releaseProperties.getVersion();
        String releaseDate = primary != null && StrUtil.isNotBlank(primary.getReleaseDate())
            ? primary.getReleaseDate()
            : releaseProperties.getReleaseDate();
        List<String> notes = primary != null && StrUtil.isNotBlank(primary.getReleaseNotes())
            ? splitNotes(primary.getReleaseNotes())
            : releaseProperties.getNotes();

        model.addAttribute("appName", appName);
        model.addAttribute("slogan", releaseProperties.getSlogan());
        model.addAttribute("version", version);
        model.addAttribute("releaseDate", releaseDate);
        model.addAttribute("notes", notes);
        model.addAttribute("platforms", platforms);
        model.addAttribute("latestApiUrl", baseUrl + "/download/latest");
        return "download";
    }

    /**
     * 统一下载跳转并累计下载次数
     */
    @GetMapping("/file/{id}")
    public void downloadFile(
        @PathVariable("id") Long id,
        HttpServletRequest request,
        HttpServletResponse response
    ) throws IOException {
        LedgerAppReleaseEntity release = appReleaseService.recordDownload(id);
        String target = resolveUrl(resolveBaseUrl(request), release.getDownloadUrl());
        response.sendRedirect(target);
    }

    /**
     * Tauri 桌面端新版本检查接口（按平台匹配数据库最新版本）
     * GET /download/latest?currentVersion=1.0.0&platform=macos-arm64
     */
    @GetMapping("/latest")
    @ResponseBody
    public R<Map<String, Object>> latest(
        @RequestParam(value = "currentVersion", required = false) String currentVersion,
        @RequestParam(value = "platform", required = false) String platform,
        HttpServletRequest request
    ) {
        String baseUrl = resolveBaseUrl(request);
        List<LedgerAppReleaseEntity> dbReleases = appReleaseService.listPublishedLatestByPlatform();
        List<Map<String, Object>> resolvedPlatforms = buildPlatformViews(baseUrl, dbReleases);
        Map<String, Object> matchedPlatform = matchPlatform(resolvedPlatforms, platform);

        String latestVersion = matchedPlatform.get("version") != null && StrUtil.isNotBlank(matchedPlatform.get("version").toString())
            ? matchedPlatform.get("version").toString().trim()
            : StrUtil.blankToDefault(releaseProperties.getVersion(), "1.0.1").trim();
        String current = StrUtil.blankToDefault(currentVersion, "").trim();
        boolean hasUpdate = StrUtil.isNotBlank(current) && compareSemver(latestVersion, current) > 0;
        boolean forceUpdate = hasUpdate && (Boolean.TRUE.equals(matchedPlatform.get("isForce")) || releaseProperties.isForceUpdate());
        String releaseDate = matchedPlatform.get("releaseDate") != null && StrUtil.isNotBlank(matchedPlatform.get("releaseDate").toString())
            ? matchedPlatform.get("releaseDate").toString()
            : releaseProperties.getReleaseDate();
        @SuppressWarnings("unchecked")
        List<String> notes = matchedPlatform.get("notes") instanceof List<?> list && !list.isEmpty()
            ? (List<String>) list
            : releaseProperties.getNotes();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("appName", releaseProperties.getAppName());
        data.put("currentVersion", current);
        data.put("latestVersion", latestVersion);
        data.put("hasUpdate", hasUpdate);
        data.put("forceUpdate", forceUpdate);
        data.put("releaseDate", releaseDate);
        data.put("notes", notes);
        data.put("downloadPageUrl", baseUrl + "/download");
        data.put("platform", matchedPlatform);
        data.put("platforms", resolvedPlatforms);
        return R.ok(data);
    }

    /**
     * 兼容 Tauri Updater 标准 JSON 清单格式
     * GET /download/latest.json
     */
    @GetMapping("/latest.json")
    @ResponseBody
    public Map<String, Object> latestJson(HttpServletRequest request) {
        String baseUrl = resolveBaseUrl(request);
        List<LedgerAppReleaseEntity> dbReleases = appReleaseService.listPublishedLatestByPlatform();
        List<Map<String, Object>> platforms = buildPlatformViews(baseUrl, dbReleases);

        Map<String, Object> platformMap = new LinkedHashMap<>();
        String topVersion = releaseProperties.getVersion();
        String topDate = releaseProperties.getReleaseDate();
        List<String> topNotes = releaseProperties.getNotes();

        for (Map<String, Object> pkg : platforms) {
            String key = String.valueOf(pkg.get("key"));
            String tauriKey = toTauriPlatformKey(key);
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("url", pkg.get("url"));
            entry.put("signature", "");
            platformMap.put(tauriKey, entry);
        }
        if (!dbReleases.isEmpty()) {
            LedgerAppReleaseEntity first = dbReleases.get(0);
            if (StrUtil.isNotBlank(first.getVersion())) topVersion = first.getVersion();
            if (StrUtil.isNotBlank(first.getReleaseDate())) topDate = first.getReleaseDate();
            if (StrUtil.isNotBlank(first.getReleaseNotes())) topNotes = splitNotes(first.getReleaseNotes());
        }
        Map<String, Object> manifest = new LinkedHashMap<>();
        manifest.put("version", topVersion);
        manifest.put("notes", String.join("\n", topNotes));
        manifest.put("pub_date", topDate + "T00:00:00Z");
        manifest.put("platforms", platformMap);
        return manifest;
    }

    private List<Map<String, Object>> buildPlatformViews(String baseUrl, List<LedgerAppReleaseEntity> dbReleases) {
        if (dbReleases != null && !dbReleases.isEmpty()) {
            return dbReleases.stream().map(row -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", row.getId());
                m.put("key", row.getPlatform());
                m.put("name", StrUtil.blankToDefault(row.getPlatformName(), row.getPlatform()));
                m.put("desc", StrUtil.blankToDefault(row.getPlatformDesc(), ""));
                m.put("format", StrUtil.blankToDefault(row.getPackageFormat(), ""));
                m.put("size", StrUtil.blankToDefault(row.getFileSizeText(), ""));
                // 通过 /download/file/{id} 统一跳转并累计下载次数
                m.put("url", baseUrl + "/download/file/" + row.getId());
                m.put("directUrl", resolveUrl(baseUrl, row.getDownloadUrl()));
                m.put("badge", "macos-arm64".equals(row.getPlatform()) ? "recommended" : "");
                m.put("sha256", StrUtil.blankToDefault(row.getSha256(), ""));
                m.put("version", StrUtil.blankToDefault(row.getVersion(), releaseProperties.getVersion()));
                m.put("releaseDate", StrUtil.blankToDefault(row.getReleaseDate(), releaseProperties.getReleaseDate()));
                m.put("isForce", Boolean.TRUE.equals(row.getIsForce()));
                m.put("notes", splitNotes(row.getReleaseNotes()));
                m.put("downloadCount", row.getDownloadCount() == null ? 0L : row.getDownloadCount());
                return m;
            }).toList();
        }
        return releaseProperties.getPlatforms().stream().map(pkg -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("key", pkg.getKey());
            m.put("name", pkg.getName());
            m.put("desc", pkg.getDesc());
            m.put("format", pkg.getFormat());
            m.put("size", pkg.getSize());
            m.put("url", resolveUrl(baseUrl, pkg.getUrl()));
            m.put("badge", StrUtil.blankToDefault(pkg.getBadge(), ""));
            m.put("sha256", StrUtil.blankToDefault(pkg.getSha256(), ""));
            m.put("version", releaseProperties.getVersion());
            m.put("releaseDate", releaseProperties.getReleaseDate());
            m.put("isForce", releaseProperties.isForceUpdate());
            m.put("notes", releaseProperties.getNotes());
            return m;
        }).toList();
    }

    private List<String> splitNotes(String notesText) {
        if (StrUtil.isBlank(notesText)) return releaseProperties.getNotes();
        return Arrays.stream(notesText.split("\\r?\\n"))
            .map(String::trim)
            .filter(StrUtil::isNotBlank)
            .toList();
    }

    private Map<String, Object> matchPlatform(List<Map<String, Object>> platforms, String platform) {
        if (platforms.isEmpty()) return Map.of();
        String normalized = StrUtil.blankToDefault(platform, "").trim().toLowerCase(Locale.ROOT);
        if (StrUtil.isNotBlank(normalized)) {
            for (Map<String, Object> item : platforms) {
                String key = String.valueOf(item.get("key")).toLowerCase(Locale.ROOT);
                if (key.equals(normalized) || key.contains(normalized) || normalized.contains(key)) {
                    return item;
                }
            }
            if (normalized.contains("darwin") || normalized.contains("mac")) {
                String prefer = normalized.contains("arm") || normalized.contains("aarch64") ? "macos-arm64" : "macos-x64";
                for (Map<String, Object> item : platforms) {
                    if (prefer.equals(item.get("key"))) return item;
                }
            } else if (normalized.contains("win")) {
                for (Map<String, Object> item : platforms) {
                    if ("windows-x64".equals(item.get("key"))) return item;
                }
            } else if (normalized.contains("ios")) {
                for (Map<String, Object> item : platforms) {
                    if ("ios".equals(item.get("key"))) return item;
                }
            } else if (normalized.contains("android")) {
                for (Map<String, Object> item : platforms) {
                    if ("android".equals(item.get("key"))) return item;
                }
            }
        }
        return platforms.get(0);
    }

    private String toTauriPlatformKey(String key) {
        return switch (StrUtil.blankToDefault(key, "")) {
            case "macos-arm64" -> "darwin-aarch64";
            case "macos-x64" -> "darwin-x86_64";
            case "windows-x64" -> "windows-x86_64";
            default -> key;
        };
    }

    private String resolveUrl(String baseUrl, String url) {
        if (StrUtil.isBlank(url)) return baseUrl + "/download";
        String trimmed = url.trim();
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed;
        }
        return baseUrl + (trimmed.startsWith("/") ? trimmed : "/" + trimmed);
    }

    private String resolveBaseUrl(HttpServletRequest request) {
        String scheme = StrUtil.blankToDefault(request.getHeader("X-Forwarded-Proto"), request.getScheme());
        String host = request.getHeader("X-Forwarded-Host");
        if (StrUtil.isNotBlank(host)) {
            return scheme + "://" + host;
        }
        int port = request.getServerPort();
        boolean defaultPort = ("http".equalsIgnoreCase(scheme) && port == 80)
            || ("https".equalsIgnoreCase(scheme) && port == 443);
        return scheme + "://" + request.getServerName() + (defaultPort ? "" : ":" + port);
    }

    public static int compareSemver(String v1, String v2) {
        String[] p1 = stripVersionPrefix(v1).split("\\.");
        String[] p2 = stripVersionPrefix(v2).split("\\.");
        int len = Math.max(p1.length, p2.length);
        for (int i = 0; i < len; i++) {
            int n1 = i < p1.length ? parseIntSafe(p1[i]) : 0;
            int n2 = i < p2.length ? parseIntSafe(p2[i]) : 0;
            if (n1 != n2) return Integer.compare(n1, n2);
        }
        return 0;
    }

    private static String stripVersionPrefix(String v) {
        if (v == null) return "0";
        String s = v.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        int dash = s.indexOf('-');
        return dash >= 0 ? s.substring(0, dash) : s;
    }

    private static int parseIntSafe(String part) {
        try {
            return Integer.parseInt(part.replaceAll("[^0-9]", ""));
        } catch (Exception ignored) {
            return 0;
        }
    }
}
