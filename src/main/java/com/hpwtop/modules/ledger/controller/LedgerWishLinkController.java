package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerWishLinkEntity;
import com.hpwtop.modules.ledger.model.form.LedgerWishLinkDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishLinkForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishLinkQueryForm;
import com.hpwtop.modules.ledger.service.LedgerWishLinkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "心愿多平台商品链接与比价")
@HpwtopRestController(value = "/ledger/wish-link",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerWishLinkController {
    private final LedgerWishLinkService service;

    @Operation(summary = "新增平台商品链接")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerWishLinkForm form) {
        return R.ok(Map.of("id", service.add(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "修改平台商品链接")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerWishLinkForm form) {
        service.update(HpwtopSecurityUtil.getCurrentUserId(), form);
        return R.ok();
    }

    @Operation(summary = "批量删除平台商品链接")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody LedgerWishLinkDeleteForm form) {
        service.delete(HpwtopSecurityUtil.getCurrentUserId(), form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询平台商品链接详情")
    @GetMapping("/info")
    public R<LedgerWishLinkEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "查询平台商品链接列表")
    @PostMapping("/list")
    public R<List<LedgerWishLinkEntity>> list(@RequestBody(required = false) LedgerWishLinkQueryForm form) {
        return R.ok(service.list(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "分页查询平台商品链接")
    @PostMapping("/page")
    public R<PageResult<LedgerWishLinkEntity>> page(@RequestBody(required = false) LedgerWishLinkQueryForm form) {
        return R.ok(service.page(HpwtopSecurityUtil.getCurrentUserId(), form));
    }
}
