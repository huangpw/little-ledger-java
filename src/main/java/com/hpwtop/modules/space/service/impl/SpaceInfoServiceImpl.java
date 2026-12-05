package com.hpwtop.modules.space.service.impl;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import com.hpwtop.core.base.BaseServiceImpl;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.modules.space.entity.SpaceInfoEntity;
import com.hpwtop.modules.space.entity.SpaceTypeEntity;
import com.hpwtop.modules.space.mapper.SpaceInfoMapper;
import com.hpwtop.modules.space.mapper.SpaceTypeMapper;
import com.hpwtop.modules.space.service.SpaceInfoService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    public Object page(JSONObject requestParams, Page<SpaceInfoEntity> page, QueryWrapper queryWrapper) {
        QueryWrapper wrapper = applyEnhancedQuery(requestParams, queryWrapper);
        Page<SpaceInfoEntity> result = super.page(page, wrapper);
        fillClassifyNames(result != null ? result.getRecords() : null);
        return result;
    }

    @Override
    public Object list(JSONObject requestParams, QueryWrapper queryWrapper) {
        QueryWrapper wrapper = applyEnhancedQuery(requestParams, queryWrapper);
        List<SpaceInfoEntity> result = super.list(wrapper);
        fillClassifyNames(result);
        return result;
    }

    @Override
    public Object info(JSONObject requestParams, Long id) {
        SpaceInfoEntity entity = (SpaceInfoEntity) super.info(requestParams, id);
        if (entity != null) {
            fillClassifyNames(Collections.singletonList(entity));
        }
        return entity;
    }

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
                if (StrUtil.isNotBlank(entity.getTitle()) && StrUtil.isBlank(existing.getTitle())) {
                    existing.setTitle(entity.getTitle().trim());
                    changed = true;
                }
                if (entity.getOrderNum() != null && existing.getOrderNum() == null) {
                    existing.setOrderNum(entity.getOrderNum());
                    changed = true;
                }
                if (StrUtil.isNotBlank(entity.getRemark()) && StrUtil.isBlank(existing.getRemark())) {
                    existing.setRemark(entity.getRemark().trim());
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
            if (StrUtil.isBlank(entity.getTitle())) {
                entity.setTitle(defaultTitleFromName(entity.getName()));
            }
            if (entity.getOrderNum() == null) {
                entity.setOrderNum(0);
            }
            if (entity.getRemark() == null) {
                entity.setRemark("");
            }
            if (entity.getVersion() == null) {
                entity.setVersion(1L);
            }
        }
        return super.add(requestParams, entity);
    }

    @Override
    public boolean update(JSONObject requestParams, SpaceInfoEntity entity) {
        if (entity != null) {
            if (entity.getTitle() != null) {
                entity.setTitle(entity.getTitle().trim());
            }
            if (entity.getName() != null) {
                entity.setName(entity.getName().trim());
            }
            if (entity.getRemark() != null) {
                entity.setRemark(entity.getRemark().trim());
            }
            if (entity.getOrderNum() == null) {
                entity.setOrderNum(0);
            }
        }
        return super.update(requestParams, entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int moveClassify(List<Long> ids, Integer classifyId) {
        if (ids == null || ids.isEmpty()) {
            throw new HpwtopException("请选择需要移动的文件", 400);
        }
        if (classifyId == null) {
            throw new HpwtopException("请选择目标分类", 400);
        }
        SpaceTypeEntity targetType = spaceTypeMapper.selectOneById(classifyId.longValue());
        if (targetType == null) {
            throw new HpwtopException("目标分类不存在", 404);
        }
        int updated = 0;
        for (Long id : ids) {
            if (id == null) {
                continue;
            }
            SpaceInfoEntity item = new SpaceInfoEntity();
            item.setId(id);
            item.setClassifyId(classifyId);
            if (updateById(item)) {
                updated++;
            }
        }
        return updated;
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

        String resolvedName = StrUtil.blankToDefault(originalFilename, StrUtil.subAfter(filePath, "/", true));
        SpaceInfoEntity entity = new SpaceInfoEntity();
        entity.setUrl(normalizedUrl);
        entity.setFilePath(filePath);
        entity.setName(resolvedName);
        entity.setTitle(defaultTitleFromName(resolvedName));
        entity.setType(resolveFileType(contentType, originalFilename, normalizedUrl));
        entity.setSize((int) Math.min(Math.max(size, 0L), Integer.MAX_VALUE));
        entity.setFileId(StrUtil.blankToDefault(fileId, StrUtil.uuid().replace("-", "")));
        entity.setClassifyId(classifyId);
        entity.setOrderNum(0);
        entity.setRemark("");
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
        created.setOrderNum(0);
        spaceTypeMapper.insertSelective(created);
        return created.getId() != null ? created.getId().intValue() : null;
    }

    private QueryWrapper applyEnhancedQuery(JSONObject requestParams, QueryWrapper queryWrapper) {
        QueryWrapper wrapper = queryWrapper != null ? queryWrapper : QueryWrapper.create();
        if (requestParams != null) {
            Integer classifyId = Convert.toInt(requestParams.get("classifyId"), null);
            String classifyCode = requestParams.getStr("classifyCode");
            if (classifyId == null && StrUtil.isNotBlank(classifyCode)) {
                SpaceTypeEntity byCode = spaceTypeMapper.selectOneByQuery(
                    QueryWrapper.create().eq(SpaceTypeEntity::getCode, classifyCode.trim()));
                if (byCode != null && byCode.getId() != null) {
                    classifyId = byCode.getId().intValue();
                } else {
                    wrapper.eq(SpaceInfoEntity::getClassifyId, -1);
                }
            }
            if (classifyId != null) {
                List<Integer> classifyIds = resolveClassifySubtreeIds(classifyId);
                if (classifyIds.size() == 1) {
                    wrapper.eq(SpaceInfoEntity::getClassifyId, classifyIds.get(0));
                } else {
                    wrapper.in(SpaceInfoEntity::getClassifyId, classifyIds);
                }
            }

            String keyWord = requestParams.getStr("keyWord");
            if (StrUtil.isNotBlank(keyWord)) {
                String kw = keyWord.trim();
                wrapper.and(w -> {
                    w.like(SpaceInfoEntity::getTitle, kw)
                        .or(SpaceInfoEntity::getName).like(kw)
                        .or(SpaceInfoEntity::getRemark).like(kw);
                });
            }
        }
        wrapper.orderBy(SpaceInfoEntity::getOrderNum, true)
            .orderBy(SpaceInfoEntity::getId, false);
        return wrapper;
    }

    private List<Integer> resolveClassifySubtreeIds(Integer rootId) {
        List<SpaceTypeEntity> allTypes = spaceTypeMapper.selectAll();
        Map<Integer, List<Integer>> childrenMap = new HashMap<>();
        for (SpaceTypeEntity t : allTypes) {
            if (t.getId() != null && t.getParentId() != null) {
                childrenMap.computeIfAbsent(t.getParentId(), k -> new ArrayList<>())
                    .add(t.getId().intValue());
            }
        }
        Set<Integer> visited = new HashSet<>();
        Deque<Integer> queue = new ArrayDeque<>();
        queue.add(rootId);
        visited.add(rootId);
        while (!queue.isEmpty()) {
            Integer current = queue.poll();
            List<Integer> children = childrenMap.get(current);
            if (children != null) {
                for (Integer child : children) {
                    if (visited.add(child)) {
                        queue.add(child);
                    }
                }
            }
        }
        return new ArrayList<>(visited);
    }

    private void fillClassifyNames(List<SpaceInfoEntity> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        Set<Long> classifyIds = new HashSet<>();
        for (SpaceInfoEntity item : records) {
            if (item != null && item.getClassifyId() != null) {
                classifyIds.add(item.getClassifyId().longValue());
            }
        }
        if (classifyIds.isEmpty()) {
            return;
        }
        List<SpaceTypeEntity> types = spaceTypeMapper.selectListByIds(classifyIds);
        Map<Integer, String> nameMap = new HashMap<>();
        for (SpaceTypeEntity t : types) {
            if (t.getId() != null) {
                nameMap.put(t.getId().intValue(), t.getName());
            }
        }
        for (SpaceInfoEntity item : records) {
            if (item != null && item.getClassifyId() != null) {
                item.setClassifyName(nameMap.getOrDefault(item.getClassifyId(), ""));
            }
        }
    }

    private String defaultTitleFromName(String filename) {
        if (StrUtil.isBlank(filename)) {
            return "";
        }
        String trimmed = filename.trim();
        int dot = trimmed.lastIndexOf('.');
        return dot > 0 ? trimmed.substring(0, dot) : trimmed;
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
