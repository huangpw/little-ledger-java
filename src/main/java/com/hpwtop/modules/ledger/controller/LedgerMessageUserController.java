package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerMessageUserEntity;
import com.hpwtop.modules.ledger.model.form.LedgerMessageUserDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerMessageUserForm;
import com.hpwtop.modules.ledger.model.form.LedgerMessageUserQueryForm;
import com.hpwtop.modules.ledger.service.LedgerMessageUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "消息阅读记录管理")
@HpwtopRestController(value = "/ledger/message-user",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerMessageUserController {
    private final LedgerMessageUserService service;

    @Operation(summary = "新增消息阅读记录")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerMessageUserForm form) {
        return R.ok(Map.of("id", service.add(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "修改消息阅读记录")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerMessageUserForm form) {
        service.update(HpwtopSecurityUtil.getCurrentUserId(), form);
        return R.ok();
    }

    @Operation(summary = "批量删除消息阅读记录")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody LedgerMessageUserDeleteForm form) {
        service.delete(HpwtopSecurityUtil.getCurrentUserId(), form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询消息阅读记录详情")
    @GetMapping("/info")
    public R<LedgerMessageUserEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "查询消息阅读记录列表")
    @PostMapping("/list")
    public R<List<LedgerMessageUserEntity>> list(@RequestBody(required = false) LedgerMessageUserQueryForm form) {
        return R.ok(service.list(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "分页查询消息阅读记录")
    @PostMapping("/page")
    public R<PageResult<LedgerMessageUserEntity>> page(@RequestBody(required = false) LedgerMessageUserQueryForm form) {
        return R.ok(service.page(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "幂等标记消息已读或未读")
    @PostMapping("/mark-read")
    public R<Map<String, Long>> markRead(@RequestBody LedgerMessageUserForm form) {
        return R.ok(Map.of("id", service.markRead(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }
}
