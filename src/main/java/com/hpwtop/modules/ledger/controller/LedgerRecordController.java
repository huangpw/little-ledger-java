package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerRecordEntity;
import com.hpwtop.modules.ledger.model.form.LedgerRecordDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerRecordForm;
import com.hpwtop.modules.ledger.model.form.LedgerRecordQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerRecordSummary;
import com.hpwtop.modules.ledger.service.LedgerRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "记账流水管理")
@HpwtopRestController(value = "/ledger/record",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerRecordController {
    private final LedgerRecordService service;

    @Operation(summary = "新增记账流水")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerRecordForm form) {
        return R.ok(Map.of("id", service.add(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "修改记账流水")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerRecordForm form) {
        service.update(HpwtopSecurityUtil.getCurrentUserId(), form);
        return R.ok();
    }

    @Operation(summary = "批量删除记账流水")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody LedgerRecordDeleteForm form) {
        service.delete(HpwtopSecurityUtil.getCurrentUserId(), form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询记账流水详情")
    @GetMapping("/info")
    public R<LedgerRecordEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "查询记账流水列表")
    @PostMapping("/list")
    public R<List<LedgerRecordEntity>> list(@RequestBody(required = false) LedgerRecordQueryForm form) {
        return R.ok(service.list(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "分页查询记账流水")
    @PostMapping("/page")
    public R<PageResult<LedgerRecordEntity>> page(@RequestBody(required = false) LedgerRecordQueryForm form) {
        return R.ok(service.page(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "统计当前筛选条件下的收支汇总")
    @PostMapping("/summary")
    public R<LedgerRecordSummary> summary(@RequestBody(required = false) LedgerRecordQueryForm form) {
        return R.ok(service.summary(HpwtopSecurityUtil.getCurrentUserId(), form));
    }
}
