package com.hpwtop.modules.space.service.impl;

import com.hpwtop.core.base.BaseServiceImpl;
import com.hpwtop.modules.space.entity.SpaceInfoEntity;
import com.hpwtop.modules.space.mapper.SpaceInfoMapper;
import com.hpwtop.modules.space.service.SpaceInfoService;
import org.springframework.stereotype.Service;

/**
 * 文件空间信息
 */
@Service
public class SpaceInfoServiceImpl extends BaseServiceImpl<SpaceInfoMapper, SpaceInfoEntity>
        implements SpaceInfoService {
}