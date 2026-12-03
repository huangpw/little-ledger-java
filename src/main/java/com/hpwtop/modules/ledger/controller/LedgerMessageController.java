package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerMessageEntity;
import com.hpwtop.modules.ledger.model.form.LedgerMessageDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerMessageForm;
import com.hpwtop.modules.ledger.model.form.LedgerMessageQueryForm;
import com.hpwtop.modules.ledger.service.LedgerMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "消息中心管理")
@HpwtopRestController(value = "/ledger/message",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerMessageController {
    private final LedgerMessageService service;

    @Operation(summary = "新增消息")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerMessageForm form) {
        return R.ok(Map.of("id", service.add(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "修改消息")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerMessageForm form) {
        service.update(HpwtopSecurityUtil.getCurrentUserId(), form);
        return R.ok();
    }

    @Operation(summary = "批量删除消息")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody LedgerMessageDeleteForm form) {
        service.delete(HpwtopSecurityUtil.getCurrentUserId(), form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询消息详情")
    @GetMapping("/info")
    public R<LedgerMessageEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "查询消息列表")
    @PostMapping("/list")
    public R<List<LedgerMessageEntity>> list(@RequestBody(required = false) LedgerMessageQueryForm form) {
        return R.ok(service.list(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "分页查询消息")
    @PostMapping("/page")
    public R<PageResult<LedgerMessageEntity>> page(@RequestBody(required = false) LedgerMessageQueryForm form) {
        return R.ok(service.page(HpwtopSecurityUtil.getCurrentUserId(), form));
    }
}
