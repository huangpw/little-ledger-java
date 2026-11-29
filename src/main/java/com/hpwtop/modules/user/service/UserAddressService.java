package com.hpwtop.modules.user.service;

import com.hpwtop.core.base.BaseService;
import com.hpwtop.modules.user.entity.UserAddressEntity;

/**
 * 用户模块-收货地址
 */
public interface UserAddressService extends BaseService<UserAddressEntity> {

    /**
     * 获取默认地址
     */
    Object getDefault(Long userId);
}
