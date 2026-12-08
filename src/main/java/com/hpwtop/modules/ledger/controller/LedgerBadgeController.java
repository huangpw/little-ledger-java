package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerBadgeEntity;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeForm;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeQueryForm;
import com.hpwtop.modules.ledger.service.LedgerBadgeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "成就徽章规则管理")
@HpwtopRestController(value = "/ledger/badge",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerBadgeController {
    private final LedgerBadgeService service;

    @Operation(summary = "新增徽章规则")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerBadgeForm form) {
        return R.ok(Map.of("id", service.add(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "修改徽章规则")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerBadgeForm form) {
        service.update(HpwtopSecurityUtil.getCurrentUserId(), form);
        return R.ok();
    }

    @Operation(summary = "批量删除徽章规则")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody LedgerBadgeDeleteForm form) {
        service.delete(HpwtopSecurityUtil.getCurrentUserId(), form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询徽章规则详情")
    @GetMapping("/info")
    public R<LedgerBadgeEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "查询徽章规则列表")
    @PostMapping("/list")
    public R<List<LedgerBadgeEntity>> list(@RequestBody(required = false) LedgerBadgeQueryForm form) {
        return R.ok(service.list(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "分页查询徽章规则")
    @PostMapping("/page")
    public R<PageResult<LedgerBadgeEntity>> page(@RequestBody(required = false) LedgerBadgeQueryForm form) {
        return R.ok(service.page(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "汇总统计徽章数量")
    @GetMapping("/summary")
    public R<Map<String, Object>> summary() {
        return R.ok(service.summary(HpwtopSecurityUtil.getCurrentUserId()));
    }
}
