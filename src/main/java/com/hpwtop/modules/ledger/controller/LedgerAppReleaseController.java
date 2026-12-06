package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerAppReleaseEntity;
import com.hpwtop.modules.ledger.model.form.LedgerAppReleaseForm;
import com.hpwtop.modules.ledger.model.form.LedgerAppReleaseQueryForm;
import com.hpwtop.modules.ledger.service.LedgerAppReleaseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "版本管理")
@HpwtopRestController(
    value = "/ledger/app-release",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE}
)
@RequiredArgsConstructor
public class LedgerAppReleaseController {

    private final LedgerAppReleaseService service;

    @ModelAttribute
    public void requireAdmin() {
        if (HpwtopSecurityUtil.getCurrentUserType() != UserTypeEnum.ADMIN) {
            throw new HpwtopException("仅后台管理员可管理客户端版本", 403);
        }
    }

    @Operation(summary = "新增版本发布记录")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerAppReleaseForm form) {
        return R.ok(Map.of("id", service.add(form, HpwtopSecurityUtil.getCurrentUserId())));
    }

    @Operation(summary = "修改版本发布记录")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerAppReleaseForm form) {
        service.update(form, HpwtopSecurityUtil.getCurrentUserId());
        return R.ok();
    }

    @Operation(summary = "批量删除版本记录")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody Map<String, List<Long>> body) {
        List<Long> ids = body == null ? List.of() : body.get("ids");
        service.delete(ids, HpwtopSecurityUtil.getCurrentUserId());
        return R.ok();
    }

    @Operation(summary = "查询版本详情")
    @GetMapping("/info")
    public R<LedgerAppReleaseEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(id));
    }

    @Operation(summary = "查询版本列表")
    @PostMapping("/list")
    public R<List<LedgerAppReleaseEntity>> list(@RequestBody(required = false) LedgerAppReleaseQueryForm form) {
        return R.ok(service.list(form));
    }

    @Operation(summary = "分页查询版本列表")
    @PostMapping("/page")
    public R<PageResult<LedgerAppReleaseEntity>> page(@RequestBody(required = false) LedgerAppReleaseQueryForm form) {
        return R.ok(service.page(form));
    }

    @Operation(summary = "设为当前平台推荐最新版")
    @PostMapping("/set-latest")
    public R<Void> setLatest(@RequestBody Map<String, Long> body) {
        Long id = body == null ? null : body.get("id");
        service.setLatest(id, HpwtopSecurityUtil.getCurrentUserId());
        return R.ok();
    }

    @Operation(summary = "上传打包好的软件安装包（Win / Mac / iOS / Android）")
    @PostMapping("/upload")
    public R<Map<String, Object>> upload(
        @RequestPart("file") MultipartFile file,
        HttpServletRequest request
    ) {
        return R.ok(service.uploadPackage(file, request));
    }
}
