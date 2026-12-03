package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerRecordAiLogEntity;
import com.hpwtop.modules.ledger.model.form.LedgerRecordAiLogDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerRecordAiLogForm;
import com.hpwtop.modules.ledger.model.form.LedgerRecordAiLogAdoptForm;
import com.hpwtop.modules.ledger.model.form.LedgerRecordAiLogQueryForm;
import com.hpwtop.modules.ledger.model.form.LedgerRecordAiLogRecognizeForm;
import com.hpwtop.modules.ledger.model.vo.LedgerRecordAiLogSummary;
import com.hpwtop.modules.ledger.service.LedgerRecordAiLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "AI识图记账记录管理")
@HpwtopRestController(value = "/ledger/record-ai-log",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerRecordAiLogController {
    private final LedgerRecordAiLogService service;

    @Operation(summary = "新增AI识图记账记录")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerRecordAiLogForm form) {
        return R.ok(Map.of("id", service.add(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "修改AI识图记账记录")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerRecordAiLogForm form) {
        service.update(HpwtopSecurityUtil.getCurrentUserId(), form);
        return R.ok();
    }

    @Operation(summary = "调用AI识别小票/账单图片并自动保存记录")
    @PostMapping("/recognize")
    public R<LedgerRecordAiLogEntity> recognize(@RequestBody LedgerRecordAiLogRecognizeForm form) {
        return R.ok(service.recognize(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "采纳AI识图草稿并保存正式记账流水")
    @PostMapping("/adopt")
    public R<Map<String, Long>> adopt(@RequestBody LedgerRecordAiLogAdoptForm form) {
        return R.ok(Map.of("recordId", service.adopt(HpwtopSecurityUtil.getCurrentUserId(),
            form == null ? null : form.id())));
    }

    @Operation(summary = "批量删除AI识图记账记录")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody LedgerRecordAiLogDeleteForm form) {
        service.delete(HpwtopSecurityUtil.getCurrentUserId(), form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询AI识图记账记录详情")
    @GetMapping("/info")
    public R<LedgerRecordAiLogEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "查询AI识图记账记录列表")
    @PostMapping("/list")
    public R<List<LedgerRecordAiLogEntity>> list(@RequestBody(required = false) LedgerRecordAiLogQueryForm form) {
        return R.ok(service.list(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "分页查询AI识图记账记录")
    @PostMapping("/page")
    public R<PageResult<LedgerRecordAiLogEntity>> page(@RequestBody(required = false) LedgerRecordAiLogQueryForm form) {
        return R.ok(service.page(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "统计AI识图记账各状态数量汇总")
    @PostMapping("/summary")
    public R<LedgerRecordAiLogSummary> summary(@RequestBody(required = false) LedgerRecordAiLogQueryForm form) {
        return R.ok(service.summary(HpwtopSecurityUtil.getCurrentUserId(), form));
    }
}
