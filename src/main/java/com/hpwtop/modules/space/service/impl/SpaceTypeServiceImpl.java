package com.hpwtop.modules.space.service.impl;

import com.hpwtop.core.base.BaseServiceImpl;
import com.hpwtop.modules.space.entity.SpaceTypeEntity;
import com.hpwtop.modules.space.mapper.SpaceTypeMapper;
import com.hpwtop.modules.space.service.SpaceTypeService;
import org.springframework.stereotype.Service;

/**
 * 文件空间信息
 */
@Service
public class SpaceTypeServiceImpl extends BaseServiceImpl<SpaceTypeMapper, SpaceTypeEntity>
        implements SpaceTypeService {
}