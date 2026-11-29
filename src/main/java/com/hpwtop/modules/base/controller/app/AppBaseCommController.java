package com.hpwtop.modules.base.controller.app;

import cn.hutool.json.JSONObject;
import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.annotation.TokenIgnore;
import com.hpwtop.core.eps.HpwtopEps;
import com.hpwtop.core.exception.HpwtopPreconditions;
import com.hpwtop.core.file.FileUploadStrategyFactory;
import com.hpwtop.core.request.R;
import com.hpwtop.modules.base.service.sys.BaseSysParamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

/**
 * app通用接口
 */
@RequiredArgsConstructor
@Tag(name = "应用通用", description = "应用通用")
@HpwtopRestController
public class AppBaseCommController {

    private final HpwtopEps hpwtopEps;

    private final BaseSysParamService baseSysParamService;

    @Value("${hpwtop.sysParam.allowKeys:[]}")
    private List<String> allowKeys;

    final private FileUploadStrategyFactory fileUploadStrategyFactory;

    @TokenIgnore
    @Operation(summary = "参数配置")
    @GetMapping("/param")
    public R param(@RequestAttribute() JSONObject requestParams) {
        String key = requestParams.get("key", String.class);
        HpwtopPreconditions.check(!allowKeys.contains(key), "非法操作");
        return R.ok(baseSysParamService.dataByKey(key));
    }

    @TokenIgnore
    @Operation(summary = "实体信息与路径", description = "系统所有的实体信息与路径，供前端自动生成代码与服务")
    @GetMapping("/eps")
    public R eps() {
        return R.ok(hpwtopEps.getApp());
    }


    @Operation(summary = "文件上传")
    @PostMapping(value = "/upload", consumes = { MediaType.MULTIPART_FORM_DATA_VALUE, MediaType.ALL_VALUE })
    public R upload(@RequestPart(value = "file", required = false) @Parameter(description = "文件") MultipartFile[] files,
        HttpServletRequest request) {
        return R.ok(fileUploadStrategyFactory.upload(files, request));
    }

    @Operation(summary = "文件上传模式")
    @GetMapping("/uploadMode")
    public R uploadMode() {
        return R.ok(fileUploadStrategyFactory.getMode());
    }
}
