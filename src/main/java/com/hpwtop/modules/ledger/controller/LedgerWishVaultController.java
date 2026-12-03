package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerWishVaultEntity;
import com.hpwtop.modules.ledger.model.form.LedgerWishVaultDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishVaultForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishVaultQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerWishVaultSummary;
import com.hpwtop.modules.ledger.service.LedgerWishVaultService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "心愿金库管理")
@HpwtopRestController(value = "/ledger/wish-vault",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerWishVaultController {
    private final LedgerWishVaultService service;

    @Operation(summary = "新增心愿金库记录")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerWishVaultForm form) {
        return R.ok(Map.of("id", service.add(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "修改心愿金库记录")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerWishVaultForm form) {
        service.update(HpwtopSecurityUtil.getCurrentUserId(), form);
        return R.ok();
    }

    @Operation(summary = "批量删除心愿金库记录")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody LedgerWishVaultDeleteForm form) {
        service.delete(HpwtopSecurityUtil.getCurrentUserId(), form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询心愿金库记录详情")
    @GetMapping("/info")
    public R<LedgerWishVaultEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "查询心愿金库记录列表")
    @PostMapping("/list")
    public R<List<LedgerWishVaultEntity>> list(@RequestBody(required = false) LedgerWishVaultQueryForm form) {
        return R.ok(service.list(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "分页查询心愿金库记录")
    @PostMapping("/page")
    public R<PageResult<LedgerWishVaultEntity>> page(@RequestBody(required = false) LedgerWishVaultQueryForm form) {
        return R.ok(service.page(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "统计心愿金库各状态页签数量及存入转出汇总")
    @PostMapping("/summary")
    public R<LedgerWishVaultSummary> summary(@RequestBody(required = false) LedgerWishVaultQueryForm form) {
        return R.ok(service.summary(HpwtopSecurityUtil.getCurrentUserId(), form));
    }
}
