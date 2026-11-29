package com.hpwtop.modules.user.controller.app;

import static com.hpwtop.modules.user.entity.table.UserAddressEntityTableDef.USER_ADDRESS_ENTITY;

import cn.hutool.json.JSONObject;
import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.base.BaseController;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.user.entity.UserAddressEntity;
import com.hpwtop.modules.user.service.UserAddressService;
import com.mybatisflex.core.query.QueryWrapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 用户模块-收货地址
 */
@Tag(name = "用户模块-收货地址", description = "用户模块-收货地址")
@HpwtopRestController(api = {"add", "delete", "update", "page", "list", "info"})
public class AppUserAddressController extends BaseController<UserAddressService, UserAddressEntity> {
    @Override
    protected void init(HttpServletRequest request, JSONObject requestParams) {
        setPageOption(
            createOp()
                .queryWrapper(
                    QueryWrapper.create()
                        .and(USER_ADDRESS_ENTITY.USER_ID.eq(HpwtopSecurityUtil.getCurrentUserId()))
                        .orderBy(
                            USER_ADDRESS_ENTITY.IS_DEFAULT.getName(), false)));

        setListOption(
            createOp()
                .queryWrapper(
                    QueryWrapper.create()
                        .and(USER_ADDRESS_ENTITY.USER_ID.eq(HpwtopSecurityUtil.getCurrentUserId()))
                        .orderBy(
                            USER_ADDRESS_ENTITY.IS_DEFAULT.getName(), false)));
    }

    @Operation(summary = "默认地址", description = "默认地址")
    @GetMapping("/default")
    public R getDefault() {
        Long userId = HpwtopSecurityUtil.getCurrentUserId();
        return R.ok(this.service.getDefault(userId));
    }
}