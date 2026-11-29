package com.hpwtop.modules.space.controller.admin;

import cn.hutool.json.JSONObject;
import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.base.BaseController;
import com.hpwtop.modules.space.entity.SpaceTypeEntity;
import com.hpwtop.modules.space.service.SpaceTypeService;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 文件空间信息
 */
@Tag(name = "文件空间信息", description = "文件空间信息")
@HpwtopRestController(api = { "add", "delete", "update", "page", "list", "info" })
public class AdminSpaceTypeController extends BaseController<SpaceTypeService, SpaceTypeEntity> {

    @Override
    protected void init(HttpServletRequest request, JSONObject requestParams) {

    }
}