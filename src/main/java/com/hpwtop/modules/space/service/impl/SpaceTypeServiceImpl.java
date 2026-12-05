package com.hpwtop.modules.space.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import com.hpwtop.core.base.BaseServiceImpl;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.modules.space.entity.SpaceTypeEntity;
import com.hpwtop.modules.space.mapper.SpaceTypeMapper;
import com.hpwtop.modules.space.service.SpaceTypeService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * 文件空间信息分类
 */
@Service
public class SpaceTypeServiceImpl extends BaseServiceImpl<SpaceTypeMapper, SpaceTypeEntity>
        implements SpaceTypeService {

    @Override
    public Object list(JSONObject requestParams, QueryWrapper queryWrapper) {
        QueryWrapper wrapper = buildOrderedWrapper(requestParams, queryWrapper);
        return super.list(requestParams, wrapper);
    }

    @Override
    public Object page(JSONObject requestParams, Page<SpaceTypeEntity> page, QueryWrapper queryWrapper) {
        QueryWrapper wrapper = buildOrderedWrapper(requestParams, queryWrapper);
        return super.page(requestParams, page, wrapper);
    }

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
        if (entity.getOrderNum() == null) {
            entity.setOrderNum(0);
        }
        return super.add(requestParams, entity);
    }

    @Override
    public boolean update(JSONObject requestParams, SpaceTypeEntity entity) {
        if (entity != null && entity.getId() != null) {
            if (entity.getParentId() != null && entity.getParentId().longValue() == entity.getId()) {
                throw new HpwtopException("上级分类不能选择自身", 400);
            }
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
            if (entity.getOrderNum() == null) {
                entity.setOrderNum(existing != null && existing.getOrderNum() != null ? existing.getOrderNum() : 0);
            }
        }
        return super.update(requestParams, entity);
    }

    @Override
    public boolean delete(JSONObject requestParams, Long... ids) {
        if (ids != null && ids.length > 0) {
            List<Integer> parentIds = Arrays.stream(ids)
                .filter(id -> id != null)
                .map(Long::intValue)
                .toList();
            if (!parentIds.isEmpty()) {
                long childCount = count(QueryWrapper.create().in(SpaceTypeEntity::getParentId, parentIds));
                if (childCount > 0) {
                    throw new HpwtopException("该分类下存在子分类，请先删除或移动子分类", 400);
                }
            }
        }
        return super.delete(requestParams, ids);
    }

    private QueryWrapper buildOrderedWrapper(JSONObject requestParams, QueryWrapper queryWrapper) {
        QueryWrapper wrapper = queryWrapper != null ? queryWrapper : QueryWrapper.create();
        String keyWord = requestParams != null ? requestParams.getStr("keyWord") : null;
        if (StrUtil.isNotBlank(keyWord)) {
            String kw = keyWord.trim();
            wrapper.and(w -> {
                w.like(SpaceTypeEntity::getName, kw)
                    .or(SpaceTypeEntity::getCode).like(kw);
            });
        }
        wrapper.orderBy(SpaceTypeEntity::getOrderNum, true)
            .orderBy(SpaceTypeEntity::getId, true);
        return wrapper;
    }
}
