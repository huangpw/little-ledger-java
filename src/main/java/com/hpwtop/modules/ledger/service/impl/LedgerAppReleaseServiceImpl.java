package com.hpwtop.modules.ledger.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.file.FileUploadStrategyFactory;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.mapper.LedgerAppReleaseMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerAppReleaseEntity;
import com.hpwtop.modules.ledger.model.form.LedgerAppReleaseForm;
import com.hpwtop.modules.ledger.model.form.LedgerAppReleaseQueryForm;
import com.hpwtop.modules.ledger.service.LedgerAppReleaseService;
import com.mybatisflex.core.query.QueryWrapper;
import jakarta.servlet.http.HttpServletRequest;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Service
@RequiredArgsConstructor
public class LedgerAppReleaseServiceImpl implements LedgerAppReleaseService {

    private static final Set<String> VALID_PLATFORMS = Set.of(
        "macos-arm64", "macos-x64", "windows-x64", "ios", "android"
    );

    private static final List<String> PLATFORM_ORDER = List.of(
        "macos-arm64", "macos-x64", "windows-x64", "ios", "android"
    );

    private static final Map<String, String[]> PLATFORM_DEFAULTS = Map.of(
        "macos-arm64", new String[]{"macOS (Apple Silicon)", "适用于 M1 / M2 / M3 / M4 芯片 Mac，原生 Tauri 桌面端", ".dmg"},
        "macos-x64",   new String[]{"macOS (Intel)", "适用于 Intel 处理器 Mac，原生 Tauri 桌面端", ".dmg"},
        "windows-x64", new String[]{"Windows (64位)", "适用于 Windows 10 / 11 (x64)，安装即用", ".exe"},
        "ios",         new String[]{"iOS 客户端", "适用于 iPhone / iPad (iOS 14+)，支持 TestFlight / IPA", ".ipa"},
        "android",     new String[]{"Android 安卓客户端", "适用于 Android 9.0 及以上手机与平板，直接安装 APK", ".apk"}
    );

    private final LedgerAppReleaseMapper mapper;
    private final FileUploadStrategyFactory fileUploadStrategyFactory;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long add(LedgerAppReleaseForm form, Long operatorId) {
        LedgerAppReleaseEntity entity = buildAndValidate(form, true);
        entity.setId(null);
        entity.setDownloadCount(0L);
        entity.setIsDeleted(false);
        entity.setCreatedBy(operatorId);
        entity.setUpdatedBy(operatorId);

        if (Boolean.TRUE.equals(entity.getIsLatest())) {
            clearPlatformLatest(entity.getPlatform(), null);
        }
        mapper.insertSelective(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(LedgerAppReleaseForm form, Long operatorId) {
        if (form == null || form.getId() == null || form.getId() <= 0) {
            throw new HpwtopException("版本记录 ID 无效", 400);
        }
        LedgerAppReleaseEntity current = findActive(form.getId());
        LedgerAppReleaseEntity changes = buildAndValidate(form, false);
        changes.setId(current.getId());
        changes.setUpdatedBy(operatorId);

        String targetPlatform = StrUtil.isNotBlank(changes.getPlatform()) ? changes.getPlatform() : current.getPlatform();
        if (Boolean.TRUE.equals(changes.getIsLatest())) {
            clearPlatformLatest(targetPlatform, current.getId());
        }
        mapper.update(changes, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids, Long operatorId) {
        if (ids == null || ids.isEmpty()) {
            throw new HpwtopException("请选择要删除的版本记录", 400);
        }
        LedgerAppReleaseEntity changes = new LedgerAppReleaseEntity();
        changes.setIsDeleted(true);
        changes.setIsLatest(false);
        changes.setUpdatedBy(operatorId);
        mapper.updateByQuery(
            changes,
            true,
            QueryWrapper.create()
                .eq(LedgerAppReleaseEntity::getIsDeleted, false)
                .in(LedgerAppReleaseEntity::getId, ids)
        );
    }

    @Override
    public LedgerAppReleaseEntity info(Long id) {
        return findActive(id);
    }

    @Override
    public List<LedgerAppReleaseEntity> list(LedgerAppReleaseQueryForm form) {
        return mapper.selectListByQuery(buildQuery(form));
    }

    @Override
    public PageResult<LedgerAppReleaseEntity> page(LedgerAppReleaseQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        return PageResult.of(mapper.paginate(page, size, buildQuery(form)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setLatest(Long id, Long operatorId) {
        LedgerAppReleaseEntity current = findActive(id);
        clearPlatformLatest(current.getPlatform(), current.getId());
        LedgerAppReleaseEntity changes = new LedgerAppReleaseEntity();
        changes.setId(current.getId());
        changes.setIsLatest(true);
        changes.setStatus(1);
        changes.setUpdatedBy(operatorId);
        mapper.update(changes, true);
    }

    @Override
    public Map<String, Object> uploadPackage(MultipartFile file, HttpServletRequest request) {
        if (file == null || file.isEmpty()) {
            throw new HpwtopException("请先选择要上传的安装包文件", 400);
        }
        String originalName = StrUtil.blankToDefault(file.getOriginalFilename(), "package.bin").trim();
        long size = file.getSize();
        String ext = "";
        int dot = originalName.lastIndexOf('.');
        if (dot >= 0 && dot < originalName.length() - 1) {
            ext = originalName.substring(dot).toLowerCase(Locale.ROOT);
        }

        String sha256 = "";
        try (InputStream in = file.getInputStream()) {
            sha256 = DigestUtil.sha256Hex(in);
        } catch (Exception e) {
            log.warn("计算安装包 SHA-256 失败: {}", e.getMessage());
        }

        Object uploaded = fileUploadStrategyFactory.upload(new MultipartFile[]{file}, request);
        String url = extractUrl(uploaded);
        if (StrUtil.isBlank(url)) {
            throw new HpwtopException("安装包上传失败，未获取到有效文件地址", 500);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("url", url);
        result.put("fileName", originalName);
        result.put("fileSize", size);
        result.put("fileSizeText", formatFileSize(size));
        result.put("packageFormat", ext);
        result.put("sha256", sha256);
        return result;
    }

    @Override
    public List<LedgerAppReleaseEntity> listPublishedLatestByPlatform() {
        List<LedgerAppReleaseEntity> allPublished = mapper.selectListByQuery(
            QueryWrapper.create()
                .eq(LedgerAppReleaseEntity::getIsDeleted, false)
                .eq(LedgerAppReleaseEntity::getStatus, 1)
                .orderBy(LedgerAppReleaseEntity::getIsLatest, false)
                .orderBy(LedgerAppReleaseEntity::getVersionCode, false)
                .orderBy(LedgerAppReleaseEntity::getId, false)
        );
        Map<String, LedgerAppReleaseEntity> bestByPlatform = new LinkedHashMap<>();
        for (LedgerAppReleaseEntity row : allPublished) {
            if (StrUtil.isBlank(row.getPlatform())) continue;
            bestByPlatform.putIfAbsent(row.getPlatform(), row);
        }
        List<LedgerAppReleaseEntity> ordered = new ArrayList<>();
        for (String key : PLATFORM_ORDER) {
            LedgerAppReleaseEntity item = bestByPlatform.remove(key);
            if (item != null) ordered.add(item);
        }
        ordered.addAll(bestByPlatform.values());
        return ordered;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LedgerAppReleaseEntity recordDownload(Long id) {
        LedgerAppReleaseEntity current = findActive(id);
        if (current.getStatus() == null || current.getStatus() != 1) {
            throw new HpwtopException("该版本暂未发布", 404);
        }
        long nextCount = (current.getDownloadCount() == null ? 0L : current.getDownloadCount()) + 1L;
        LedgerAppReleaseEntity changes = new LedgerAppReleaseEntity();
        changes.setId(current.getId());
        changes.setDownloadCount(nextCount);
        mapper.update(changes, true);
        current.setDownloadCount(nextCount);
        return current;
    }

    private LedgerAppReleaseEntity findActive(Long id) {
        if (id == null || id <= 0) {
            throw new HpwtopException("版本记录 ID 无效", 400);
        }
        LedgerAppReleaseEntity entity = mapper.selectOneByQuery(
            QueryWrapper.create()
                .eq(LedgerAppReleaseEntity::getId, id)
                .eq(LedgerAppReleaseEntity::getIsDeleted, false)
        );
        if (entity == null) {
            throw new HpwtopException("版本记录不存在", 404);
        }
        return entity;
    }

    private void clearPlatformLatest(String platform, Long excludeId) {
        QueryWrapper query = QueryWrapper.create()
            .eq(LedgerAppReleaseEntity::getPlatform, platform)
            .eq(LedgerAppReleaseEntity::getIsDeleted, false)
            .eq(LedgerAppReleaseEntity::getIsLatest, true);
        if (excludeId != null) {
            query.ne(LedgerAppReleaseEntity::getId, excludeId);
        }
        LedgerAppReleaseEntity reset = new LedgerAppReleaseEntity();
        reset.setIsLatest(false);
        mapper.updateByQuery(reset, true, query);
    }

    private LedgerAppReleaseEntity buildAndValidate(LedgerAppReleaseForm form, boolean creating) {
        if (form == null) {
            throw new HpwtopException("请求参数不能为空", 400);
        }
        LedgerAppReleaseEntity entity = new LedgerAppReleaseEntity();
        String platform = StrUtil.trim(form.getPlatform());
        String version = StrUtil.trim(form.getVersion());
        if (creating && StrUtil.isBlank(version)) {
            throw new HpwtopException("版本号不能为空", 400);
        }
        if (creating && StrUtil.isBlank(platform)) {
            throw new HpwtopException("请选择目标平台", 400);
        }
        if (StrUtil.isNotBlank(platform) && !VALID_PLATFORMS.contains(platform)) {
            throw new HpwtopException("不支持的平台编码：" + platform, 400);
        }

        String[] defaults = StrUtil.isNotBlank(platform) ? PLATFORM_DEFAULTS.get(platform) : null;
        entity.setAppName(StrUtil.isNotBlank(form.getAppName()) ? form.getAppName().trim() : (creating ? "拾账记" : null));
        if (StrUtil.isNotBlank(version)) {
            entity.setVersion(version);
            entity.setVersionCode(form.getVersionCode() != null && form.getVersionCode() > 0
                ? form.getVersionCode()
                : computeVersionCode(version));
        } else if (form.getVersionCode() != null) {
            entity.setVersionCode(form.getVersionCode());
        }
        if (StrUtil.isNotBlank(platform)) {
            entity.setPlatform(platform);
        }
        if (StrUtil.isNotBlank(form.getPlatformName())) {
            entity.setPlatformName(form.getPlatformName().trim());
        } else if (creating && defaults != null) {
            entity.setPlatformName(defaults[0]);
        }
        if (form.getPlatformDesc() != null) {
            entity.setPlatformDesc(form.getPlatformDesc().trim());
        } else if (creating && defaults != null) {
            entity.setPlatformDesc(defaults[1]);
        }
        if (form.getPackageFormat() != null) {
            entity.setPackageFormat(form.getPackageFormat().trim());
        } else if (creating && defaults != null) {
            entity.setPackageFormat(defaults[2]);
        }
        if (form.getFileName() != null) entity.setFileName(form.getFileName().trim());
        if (form.getFileSize() != null) {
            entity.setFileSize(Math.max(0L, form.getFileSize()));
            if (StrUtil.isBlank(form.getFileSizeText()) && form.getFileSize() > 0) {
                entity.setFileSizeText(formatFileSize(form.getFileSize()));
            }
        }
        if (StrUtil.isNotBlank(form.getFileSizeText())) {
            entity.setFileSizeText(form.getFileSizeText().trim());
        }
        if (form.getDownloadUrl() != null) entity.setDownloadUrl(form.getDownloadUrl().trim());
        if (form.getSha256() != null) entity.setSha256(form.getSha256().trim());
        if (form.getReleaseNotes() != null) entity.setReleaseNotes(form.getReleaseNotes().trim());
        if (StrUtil.isNotBlank(form.getReleaseDate())) {
            entity.setReleaseDate(form.getReleaseDate().trim());
        } else if (creating) {
            entity.setReleaseDate(LocalDate.now().toString());
        }
        if (form.getIsForce() != null) entity.setIsForce(form.getIsForce());
        else if (creating) entity.setIsForce(false);
        if (form.getIsLatest() != null) entity.setIsLatest(form.getIsLatest());
        else if (creating) entity.setIsLatest(true);
        if (form.getStatus() != null) entity.setStatus(form.getStatus());
        else if (creating) entity.setStatus(1);
        if (form.getRemark() != null) entity.setRemark(form.getRemark().trim());
        return entity;
    }

    private QueryWrapper buildQuery(LedgerAppReleaseQueryForm form) {
        QueryWrapper query = QueryWrapper.create().eq(LedgerAppReleaseEntity::getIsDeleted, false);
        if (form != null) {
            if (StrUtil.isNotBlank(form.getPlatform())) {
                query.eq(LedgerAppReleaseEntity::getPlatform, form.getPlatform().trim());
            }
            if (form.getStatus() != null) {
                query.eq(LedgerAppReleaseEntity::getStatus, form.getStatus());
            }
            if (form.getIsLatest() != null) {
                query.eq(LedgerAppReleaseEntity::getIsLatest, form.getIsLatest());
            }
            if (StrUtil.isNotBlank(form.getKeyWord())) {
                String kw = form.getKeyWord().trim();
                query.and(w -> {
                    w.like(LedgerAppReleaseEntity::getVersion, kw)
                        .or(LedgerAppReleaseEntity::getPlatformName).like(kw)
                        .or(LedgerAppReleaseEntity::getFileName).like(kw)
                        .or(LedgerAppReleaseEntity::getReleaseNotes).like(kw)
                        .or(LedgerAppReleaseEntity::getRemark).like(kw);
                });
            }
        }
        query.orderBy(LedgerAppReleaseEntity::getIsLatest, false)
            .orderBy(LedgerAppReleaseEntity::getVersionCode, false)
            .orderBy(LedgerAppReleaseEntity::getId, false);
        return query;
    }

    private static int computeVersionCode(String version) {
        String clean = version.trim();
        if (clean.startsWith("v") || clean.startsWith("V")) clean = clean.substring(1);
        int dash = clean.indexOf('-');
        if (dash >= 0) clean = clean.substring(0, dash);
        String[] parts = clean.split("\\.");
        int major = parts.length > 0 ? parseInt(parts[0]) : 0;
        int minor = parts.length > 1 ? parseInt(parts[1]) : 0;
        int patch = parts.length > 2 ? parseInt(parts[2]) : 0;
        return major * 10000 + minor * 100 + patch;
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9]", ""));
        } catch (Exception ignored) {
            return 0;
        }
    }

    private static String formatFileSize(long bytes) {
        if (bytes <= 0) return "0 B";
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.ROOT, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.ROOT, "%.1f MB", mb);
        return String.format(Locale.ROOT, "%.2f GB", mb / 1024.0);
    }

    @SuppressWarnings("unchecked")
    private static String extractUrl(Object uploaded) {
        if (uploaded == null) return "";
        if (uploaded instanceof String s) return s.trim();
        if (uploaded instanceof Map<?, ?> map) {
            Object u = map.get("url");
            if (u != null) return u.toString().trim();
        }
        if (uploaded instanceof List<?> list && !list.isEmpty()) {
            return extractUrl(list.get(0));
        }
        return uploaded.toString().trim();
    }
}
