package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.modules.ledger.model.entity.LedgerIconEntity;
import com.hpwtop.modules.ledger.model.form.LedgerIconDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerIconForm;
import com.hpwtop.modules.ledger.model.form.LedgerIconQueryForm;
import com.hpwtop.modules.ledger.service.LedgerIconService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "图标管理")
@HpwtopRestController(value = "/ledger/icon",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerIconController {
    private final LedgerIconService service;

    @Operation(summary = "新增图标")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerIconForm form) {
        return R.ok(Map.of("id", service.add(form)));
    }

    @Operation(summary = "修改图标")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerIconForm form) {
        service.update(form);
        return R.ok();
    }

    @Operation(summary = "批量删除图标")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody LedgerIconDeleteForm form) {
        service.delete(form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询图标详情")
    @GetMapping("/info")
    public R<LedgerIconEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(id));
    }

    @Operation(summary = "查询图标列表")
    @PostMapping("/list")
    public R<List<LedgerIconEntity>> list(@RequestBody(required = false) LedgerIconQueryForm form) {
        return R.ok(service.list(form));
    }

    @Operation(summary = "分页查询图标")
    @PostMapping("/page")
    public R<PageResult<LedgerIconEntity>> page(@RequestBody(required = false) LedgerIconQueryForm form) {
        return R.ok(service.page(form));
    }

    @Operation(summary = "查询图标分组标签列表")
    @GetMapping("/groups")
    public R<List<String>> groups(
        @RequestParam(value = "scene", required = false) String scene,
        @RequestParam(value = "status", required = false) Integer status) {
        return R.ok(service.groups(scene, status));
    }
}
