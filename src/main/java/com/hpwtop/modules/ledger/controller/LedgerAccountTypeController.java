package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountTypeEntity;
import com.hpwtop.modules.ledger.model.form.LedgerAccountTypeDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerAccountTypeForm;
import com.hpwtop.modules.ledger.model.form.LedgerAccountTypeQueryForm;
import com.hpwtop.modules.ledger.service.LedgerAccountTypeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "账户类型管理")
@HpwtopRestController(value = "/ledger/accountType",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerAccountTypeController {
    private final LedgerAccountTypeService service;

    @ModelAttribute
    public void requireAdmin() {
        if (HpwtopSecurityUtil.getCurrentUserType() != UserTypeEnum.ADMIN) {
            throw new HpwtopException("仅后台用户可管理账户类型", 403);
        }
    }

    @Operation(summary = "新增账户类型")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerAccountTypeForm form) {
        return R.ok(Map.of("id", service.add(form, HpwtopSecurityUtil.getCurrentUserId())));
    }

    @Operation(summary = "修改账户类型")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerAccountTypeForm form) {
        service.update(form, HpwtopSecurityUtil.getCurrentUserId());
        return R.ok();
    }

    @Operation(summary = "批量删除账户类型")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody(required = false) LedgerAccountTypeDeleteForm form) {
        service.delete(form == null ? null : form.ids(), HpwtopSecurityUtil.getCurrentUserId());
        return R.ok();
    }

    @Operation(summary = "查询账户类型详情")
    @GetMapping("/info")
    public R<LedgerAccountTypeEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(id));
    }

    @Operation(summary = "查询账户类型列表")
    @PostMapping("/list")
    public R<List<LedgerAccountTypeEntity>> list(@RequestBody(required = false) LedgerAccountTypeQueryForm form) {
        return R.ok(service.list(form));
    }

    @Operation(summary = "分页查询账户类型")
    @PostMapping("/page")
    public R<PageResult<LedgerAccountTypeEntity>> page(@RequestBody(required = false) LedgerAccountTypeQueryForm form) {
        return R.ok(service.page(form));
    }

    @Operation(summary = "查询账户类型树")
    @GetMapping("/tree")
    public R<List<LedgerAccountTypeEntity>> tree(
        @RequestParam(value = "status", required = false) Integer status,
        @RequestParam(value = "accountNature", required = false) Integer accountNature,
        @RequestParam(value = "isSelectable", required = false) Boolean isSelectable,
        @RequestParam(value = "keyWord", required = false) String keyWord) {
        LedgerAccountTypeQueryForm form = new LedgerAccountTypeQueryForm();
        form.setStatus(status);
        form.setAccountNature(accountNature);
        form.setIsSelectable(isSelectable);
        form.setKeyWord(keyWord);
        return R.ok(service.tree(form));
    }
}
