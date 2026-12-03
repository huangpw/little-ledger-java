package com.hpwtop.modules.space.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import com.hpwtop.core.base.BaseServiceImpl;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.modules.space.entity.SpaceTypeEntity;
import com.hpwtop.modules.space.mapper.SpaceTypeMapper;
import com.hpwtop.modules.space.service.SpaceTypeService;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.stereotype.Service;

/**
 * 文件空间信息分类
 */
@Service
public class SpaceTypeServiceImpl extends BaseServiceImpl<SpaceTypeMapper, SpaceTypeEntity>
        implements SpaceTypeService {

    @Override
    public Object add(JSONObject requestParams, SpaceTypeEntity entity) {
        if (entity == null || StrUtil.isBlank(entity.getCode())) {
            throw new HpwtopException("分类编码不能为空", 400);
        }
        String code = entity.getCode().trim();
        if (code.length() > 64) {
            throw new HpwtopException("分类编码不能超过 64 个字符", 400);
        }
        long exists = count(QueryWrapper.create().eq(SpaceTypeEntity::getCode, code));
        if (exists > 0) {
            throw new HpwtopException("分类编码 " + code + " 已存在", 409);
        }
        entity.setCode(code);
        return super.add(requestParams, entity);
    }

    @Override
    public boolean update(JSONObject requestParams, SpaceTypeEntity entity) {
        if (entity != null && entity.getId() != null) {
            SpaceTypeEntity existing = getById(entity.getId());
            if (existing != null && StrUtil.isNotBlank(existing.getCode())) {
                // 编码新增后只读，修改时禁止变更
                if (StrUtil.isNotBlank(entity.getCode())
                        && !existing.getCode().equals(entity.getCode().trim())) {
                    throw new HpwtopException("分类编码不可修改", 400);
                }
                entity.setCode(existing.getCode());
            } else if (entity.getCode() != null) {
                String code = entity.getCode().trim();
                if (StrUtil.isBlank(code)) {
                    throw new HpwtopException("分类编码不能为空", 400);
                }
                long exists = count(QueryWrapper.create()
                    .eq(SpaceTypeEntity::getCode, code)
                    .ne(SpaceTypeEntity::getId, entity.getId()));
                if (exists > 0) {
                    throw new HpwtopException("分类编码 " + code + " 已存在", 409);
                }
                entity.setCode(code);
            }
        }
        return super.update(requestParams, entity);
    }
}
