package com.hpwtop.modules.base.controller.admin;


import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.annotation.TokenIgnore;
import com.hpwtop.core.exception.HpwtopPreconditions;
import com.hpwtop.core.request.R;
import com.hpwtop.modules.base.dto.sys.CodeContentDto;
import com.hpwtop.modules.base.service.sys.BaseCodingService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;

/**
 * ai 编码
 */
@HpwtopRestController
@RequiredArgsConstructor
public class AdminBaseCodingController {

    private final BaseCodingService baseCodingService;

    @TokenIgnore
    @Operation(summary = "获取模块目录结构", description = "获取模块目录结构")
    @GetMapping("/getModuleTree")
    public R getModuleTree() {
        return R.ok(baseCodingService.getModuleTree());
    }

    @TokenIgnore
    @Operation(summary = "创建代码", description = "创建代码")
    @PostMapping("/createCode")
    public R createCode(@RequestAttribute JSONObject requestParams) {
        JSONArray codes = requestParams.get("codes", JSONArray.class);
        HpwtopPreconditions.checkEmpty(codes);
        this.baseCodingService.createCode(codes.toList(CodeContentDto.class));
        return R.ok();
    }
}
