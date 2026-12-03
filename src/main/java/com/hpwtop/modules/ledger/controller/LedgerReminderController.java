package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerReminderEntity;
import com.hpwtop.modules.ledger.model.form.LedgerReminderDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerReminderForm;
import com.hpwtop.modules.ledger.model.form.LedgerReminderQueryForm;
import com.hpwtop.modules.ledger.service.LedgerReminderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "记账提醒配置管理")
@HpwtopRestController(value = "/ledger/reminder",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerReminderController {
    private final LedgerReminderService service;

    @Operation(summary = "新增记账提醒配置")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerReminderForm form) {
        return R.ok(Map.of("id", service.add(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "修改记账提醒配置")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerReminderForm form) {
        service.update(HpwtopSecurityUtil.getCurrentUserId(), form);
        return R.ok();
    }

    @Operation(summary = "批量删除记账提醒配置")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody LedgerReminderDeleteForm form) {
        service.delete(HpwtopSecurityUtil.getCurrentUserId(), form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询记账提醒配置详情")
    @GetMapping("/info")
    public R<LedgerReminderEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "查询记账提醒配置列表")
    @PostMapping("/list")
    public R<List<LedgerReminderEntity>> list(@RequestBody(required = false) LedgerReminderQueryForm form) {
        return R.ok(service.list(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "分页查询记账提醒配置")
    @PostMapping("/page")
    public R<PageResult<LedgerReminderEntity>> page(@RequestBody(required = false) LedgerReminderQueryForm form) {
        return R.ok(service.page(HpwtopSecurityUtil.getCurrentUserId(), form));
    }
}
