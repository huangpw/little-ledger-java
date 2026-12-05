package com.hpwtop.modules.space.service;

import com.hpwtop.core.base.BaseService;
import com.hpwtop.modules.space.entity.SpaceInfoEntity;
import java.util.List;

/**
 * 文件空间信息
 */
public interface SpaceInfoService extends BaseService<SpaceInfoEntity> {

    /**
     * 记录已上传的文件信息到文件空间表（按 URL 幂等去重）
     */
    SpaceInfoEntity recordUploadedFile(
        String url,
        String filePath,
        String originalFilename,
        String contentType,
        long size,
        String fileId,
        Integer classifyId
    );

    /**
     * 按名称查找空间分类 ID，不存在时自动新增
     */
    Integer ensureSpaceTypeByName(String name);

    /**
     * 批量移动文件到目标分类
     */
    int moveClassify(List<Long> ids, Integer classifyId);
}
