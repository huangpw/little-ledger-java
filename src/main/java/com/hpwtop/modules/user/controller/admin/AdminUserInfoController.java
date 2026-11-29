package com.hpwtop.modules.user.controller.admin;

import static com.hpwtop.modules.user.entity.table.UserInfoEntityTableDef.USER_INFO_ENTITY;

import cn.hutool.json.JSONObject;
import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.base.BaseController;
import com.hpwtop.modules.user.entity.UserInfoEntity;
import com.hpwtop.modules.user.service.UserInfoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

@Tag(name = "用户信息", description = "用户信息")
@HpwtopRestController(api = {"add", "delete", "update", "page", "list", "info"})
public class AdminUserInfoController extends BaseController<UserInfoService, UserInfoEntity> {

    @Override
    protected void init(HttpServletRequest request, JSONObject requestParams) {

        setPageOption(createOp().fieldEq(USER_INFO_ENTITY.STATUS, USER_INFO_ENTITY.GENDER,
                USER_INFO_ENTITY.LOGIN_TYPE)
            .keyWordLikeFields(USER_INFO_ENTITY.NICK_NAME, USER_INFO_ENTITY.PHONE));
    }
}
