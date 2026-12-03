package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerAiPromptEntity;
import com.hpwtop.modules.ledger.model.form.LedgerAiPromptDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerAiPromptForm;
import com.hpwtop.modules.ledger.model.form.LedgerAiPromptQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerAiPromptSummary;
import com.hpwtop.modules.ledger.service.LedgerAiPromptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "AI提示词管理")
@HpwtopRestController(value = "/ledger/ai-prompt",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerAiPromptController {
    private final LedgerAiPromptService service;

    @Operation(summary = "新增AI提示词")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerAiPromptForm form) {
        return R.ok(Map.of("id", service.add(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "修改AI提示词")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerAiPromptForm form) {
        service.update(HpwtopSecurityUtil.getCurrentUserId(), form);
        return R.ok();
    }

    @Operation(summary = "批量删除AI提示词")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody LedgerAiPromptDeleteForm form) {
        service.delete(HpwtopSecurityUtil.getCurrentUserId(), form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询AI提示词详情")
    @GetMapping("/info")
    public R<LedgerAiPromptEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "按场景编码查询启用中的AI提示词")
    @GetMapping("/by-code")
    public R<LedgerAiPromptEntity> byCode(@RequestParam("promptCode") String promptCode) {
        return R.ok(service.getByCode(HpwtopSecurityUtil.getCurrentUserId(), promptCode));
    }

    @Operation(summary = "查询AI提示词列表")
    @PostMapping("/list")
    public R<List<LedgerAiPromptEntity>> list(@RequestBody(required = false) LedgerAiPromptQueryForm form) {
        return R.ok(service.list(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "分页查询AI提示词")
    @PostMapping("/page")
    public R<PageResult<LedgerAiPromptEntity>> page(@RequestBody(required = false) LedgerAiPromptQueryForm form) {
        return R.ok(service.page(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "统计AI提示词启用/停用数量汇总")
    @PostMapping("/summary")
    public R<LedgerAiPromptSummary> summary(@RequestBody(required = false) LedgerAiPromptQueryForm form) {
        return R.ok(service.summary(HpwtopSecurityUtil.getCurrentUserId(), form));
    }
}
