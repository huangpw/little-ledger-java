package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerBadgeUserEntity;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeEvaluateForm;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeUserDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeUserForm;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeUserQueryForm;
import com.hpwtop.modules.ledger.service.LedgerBadgeUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "用户徽章与进度管理")
@HpwtopRestController(value = "/ledger/badge-user",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerBadgeUserController {
    private final LedgerBadgeUserService service;

    @Operation(summary = "新增或人工发放用户徽章")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerBadgeUserForm form) {
        return R.ok(Map.of("id", service.add(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "修改用户徽章进度与状态")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerBadgeUserForm form) {
        service.update(HpwtopSecurityUtil.getCurrentUserId(), form);
        return R.ok();
    }

    @Operation(summary = "批量删除用户徽章记录")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody LedgerBadgeUserDeleteForm form) {
        service.delete(HpwtopSecurityUtil.getCurrentUserId(), form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询用户徽章详情")
    @GetMapping("/info")
    public R<LedgerBadgeUserEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "查询用户徽章列表")
    @PostMapping("/list")
    public R<List<LedgerBadgeUserEntity>> list(@RequestBody(required = false) LedgerBadgeUserQueryForm form) {
        return R.ok(service.list(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "分页查询用户徽章")
    @PostMapping("/page")
    public R<PageResult<LedgerBadgeUserEntity>> page(@RequestBody(required = false) LedgerBadgeUserQueryForm form) {
        return R.ok(service.page(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "实时评估并同步用户全部徽章进度与解锁状态")
    @PostMapping("/evaluate")
    public R<Map<String, Object>> evaluate(@RequestBody(required = false) LedgerBadgeEvaluateForm form) {
        return R.ok(service.evaluate(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "切换佩戴或取消佩戴指定徽章")
    @PostMapping("/wear")
    public R<Void> wear(@RequestBody LedgerBadgeUserForm form) {
        service.wear(
            HpwtopSecurityUtil.getCurrentUserId(),
            form == null ? null : form.getId(),
            form == null ? Boolean.TRUE : form.getIsWorn());
        return R.ok();
    }
}
