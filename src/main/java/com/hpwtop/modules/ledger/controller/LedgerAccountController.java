package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountTypeEntity;
import com.hpwtop.modules.ledger.model.form.LedgerAccountDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerAccountForm;
import com.hpwtop.modules.ledger.model.form.LedgerAccountQueryForm;
import com.hpwtop.modules.ledger.model.form.LedgerAccountTypeQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerAccountGroup;
import com.hpwtop.modules.ledger.service.LedgerAccountService;
import com.hpwtop.modules.ledger.service.LedgerAccountTypeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "用户资金账户")
@HpwtopRestController(value = "/ledger/account",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerAccountController {
    private final LedgerAccountService service;
    private final LedgerAccountTypeService typeService;

    @Operation(summary = "新增资金账户")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerAccountForm form) {
        return R.ok(Map.of("id", service.add(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "修改资金账户")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerAccountForm form) {
        service.update(HpwtopSecurityUtil.getCurrentUserId(), form);
        return R.ok();
    }

    @Operation(summary = "批量删除资金账户")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody(required = false) LedgerAccountDeleteForm form) {
        service.delete(HpwtopSecurityUtil.getCurrentUserId(), form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询资金账户详情")
    @GetMapping("/info")
    public R<LedgerAccountEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "查询资金账户列表")
    @PostMapping("/list")
    public R<List<LedgerAccountEntity>> list(@RequestBody(required = false) LedgerAccountQueryForm form) {
        return R.ok(service.list(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "分页查询资金账户")
    @PostMapping("/page")
    public R<PageResult<LedgerAccountEntity>> page(@RequestBody(required = false) LedgerAccountQueryForm form) {
        return R.ok(service.page(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "按一级账户类型分组查询资金账户")
    @GetMapping("/tree")
    public R<List<LedgerAccountGroup>> tree(@ParameterObject @ModelAttribute LedgerAccountQueryForm form) {
        return R.ok(service.tree(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "查询启用的账户类型树")
    @GetMapping("/typeTree")
    public R<List<LedgerAccountTypeEntity>> typeTree() {
        LedgerAccountTypeQueryForm form = new LedgerAccountTypeQueryForm();
        form.setStatus(1);
        return R.ok(typeService.tree(form));
    }
}
