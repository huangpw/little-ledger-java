package com.hpwtop.modules.space.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import com.hpwtop.core.base.BaseServiceImpl;
import com.hpwtop.modules.space.entity.SpaceInfoEntity;
import com.hpwtop.modules.space.entity.SpaceTypeEntity;
import com.hpwtop.modules.space.mapper.SpaceInfoMapper;
import com.hpwtop.modules.space.mapper.SpaceTypeMapper;
import com.hpwtop.modules.space.service.SpaceInfoService;
import com.mybatisflex.core.query.QueryWrapper;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 文件空间信息
 */
@Service
@RequiredArgsConstructor
public class SpaceInfoServiceImpl extends BaseServiceImpl<SpaceInfoMapper, SpaceInfoEntity>
        implements SpaceInfoService {

    private final SpaceTypeMapper spaceTypeMapper;

    private static final Set<String> IMAGE_EXTS = Set.of(
        "png", "jpg", "jpeg", "gif", "webp", "svg", "bmp", "ico", "avif", "heic");
    private static final Set<String> VIDEO_EXTS = Set.of("mp4", "mov", "webm", "avi", "mkv", "flv");
    private static final Set<String> AUDIO_EXTS = Set.of("mp3", "wav", "aac", "ogg", "flac", "m4a");

    @Override
    public Object add(JSONObject requestParams, SpaceInfoEntity entity) {
        if (entity != null && StrUtil.isNotBlank(entity.getUrl())) {
            SpaceInfoEntity existing = getOne(
                QueryWrapper.create().eq(SpaceInfoEntity::getUrl, entity.getUrl().trim()));
            if (existing != null) {
                boolean changed = false;
                if (entity.getClassifyId() != null && !entity.getClassifyId().equals(existing.getClassifyId())) {
                    existing.setClassifyId(entity.getClassifyId());
                    changed = true;
                }
                if (StrUtil.isNotBlank(entity.getFileId()) && StrUtil.isBlank(existing.getFileId())) {
                    existing.setFileId(entity.getFileId());
                    changed = true;
                }
                if (StrUtil.isNotBlank(entity.getName()) && StrUtil.isBlank(existing.getName())) {
                    existing.setName(entity.getName());
                    changed = true;
                }
                if (changed) {
                    updateById(existing);
                }
                return existing.getId();
            }
            if (StrUtil.isBlank(entity.getType())) {
                entity.setType(resolveFileType(null, entity.getName(), entity.getUrl()));
            }
            if (entity.getVersion() == null) {
                entity.setVersion(1L);
            }
        }
        return super.add(requestParams, entity);
    }

    @Override
    public SpaceInfoEntity recordUploadedFile(
        String url,
        String filePath,
        String originalFilename,
        String contentType,
        long size,
        String fileId,
        Integer classifyId
    ) {
        if (StrUtil.isBlank(url)) {
            return null;
        }
        String normalizedUrl = url.trim();
        SpaceInfoEntity existing = getOne(
            QueryWrapper.create().eq(SpaceInfoEntity::getUrl, normalizedUrl));
        if (existing != null) {
            if (classifyId != null && !classifyId.equals(existing.getClassifyId())) {
                existing.setClassifyId(classifyId);
                updateById(existing);
            }
            return existing;
        }

        SpaceInfoEntity entity = new SpaceInfoEntity();
        entity.setUrl(normalizedUrl);
        entity.setFilePath(filePath);
        entity.setName(StrUtil.blankToDefault(originalFilename, StrUtil.subAfter(filePath, "/", true)));
        entity.setType(resolveFileType(contentType, originalFilename, normalizedUrl));
        entity.setSize((int) Math.min(Math.max(size, 0L), Integer.MAX_VALUE));
        entity.setFileId(StrUtil.blankToDefault(fileId, StrUtil.uuid().replace("-", "")));
        entity.setClassifyId(classifyId);
        entity.setVersion(1L);
        save(entity);
        return entity;
    }

    @Override
    public Integer ensureSpaceTypeByName(String name) {
        if (StrUtil.isBlank(name)) {
            return null;
        }
        String trimmed = name.trim();
        SpaceTypeEntity existing = spaceTypeMapper.selectOneByQuery(
            QueryWrapper.create()
                .eq(SpaceTypeEntity::getCode, trimmed)
                .or(SpaceTypeEntity::getName).eq(trimmed));
        if (existing != null && existing.getId() != null) {
            return existing.getId().intValue();
        }
        SpaceTypeEntity created = new SpaceTypeEntity();
        created.setName(trimmed);
        created.setCode(trimmed);
        spaceTypeMapper.insertSelective(created);
        return created.getId() != null ? created.getId().intValue() : null;
    }

    private String resolveFileType(String contentType, String filename, String url) {
        if (StrUtil.isNotBlank(contentType)) {
            String lower = contentType.trim().toLowerCase(Locale.ROOT);
            if (lower.startsWith("image/")) {
                return "image";
            }
            if (lower.startsWith("video/")) {
                return "video";
            }
            if (lower.startsWith("audio/")) {
                return "audio";
            }
        }
        String target = StrUtil.blankToDefault(filename, url);
        if (StrUtil.isNotBlank(target) && target.contains(".")) {
            String ext = StrUtil.subAfter(target, ".", true).toLowerCase(Locale.ROOT);
            int qIdx = ext.indexOf('?');
            if (qIdx >= 0) {
                ext = ext.substring(0, qIdx);
            }
            if (IMAGE_EXTS.contains(ext)) {
                return "image";
            }
            if (VIDEO_EXTS.contains(ext)) {
                return "video";
            }
            if (AUDIO_EXTS.contains(ext)) {
                return "audio";
            }
        }
        return "file";
    }
}
