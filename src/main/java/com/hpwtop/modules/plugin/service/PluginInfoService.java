package com.hpwtop.modules.plugin.service;

import com.hpwtop.core.base.BaseService;
import com.hpwtop.modules.plugin.entity.PluginInfoEntity;

public interface PluginInfoService extends BaseService<PluginInfoEntity> {
    PluginInfoEntity getByKey(String key);

    PluginInfoEntity getPluginInfoEntityByHook(String hook);

    PluginInfoEntity getPluginInfoEntityById(Long id);
}
