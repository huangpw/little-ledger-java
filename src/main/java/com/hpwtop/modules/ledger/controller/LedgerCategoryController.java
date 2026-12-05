package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerCategoryEntity;
import com.hpwtop.modules.ledger.model.form.LedgerCategoryDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerCategoryForm;
import com.hpwtop.modules.ledger.model.form.LedgerCategoryQueryForm;
import com.hpwtop.modules.ledger.service.LedgerCategoryService;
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

@Tag(name = "收支分类管理")
@HpwtopRestController(value = "/ledger/category",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerCategoryController {
    private final LedgerCategoryService service;

    @Operation(summary = "新增收支分类")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerCategoryForm form) {
        return R.ok(Map.of("id", service.add(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "修改收支分类")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerCategoryForm form) {
        service.update(HpwtopSecurityUtil.getCurrentUserId(), form);
        return R.ok();
    }

    @Operation(summary = "批量删除收支分类")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody(required = false) LedgerCategoryDeleteForm form) {
        service.delete(HpwtopSecurityUtil.getCurrentUserId(), form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询收支分类详情")
    @GetMapping("/info")
    public R<LedgerCategoryEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "查询收支分类列表")
    @PostMapping("/list")
    public R<List<LedgerCategoryEntity>> list(@RequestBody(required = false) LedgerCategoryQueryForm form) {
        return R.ok(service.list(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "分页查询收支分类")
    @PostMapping("/page")
    public R<PageResult<LedgerCategoryEntity>> page(@RequestBody(required = false) LedgerCategoryQueryForm form) {
        return R.ok(service.page(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "查询收支分类树")
    @GetMapping("/tree")
    public R<List<LedgerCategoryEntity>> tree(@ParameterObject @ModelAttribute LedgerCategoryQueryForm form) {
        return R.ok(service.tree(HpwtopSecurityUtil.getCurrentUserId(), form));
    }
}
