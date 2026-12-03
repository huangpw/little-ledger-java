package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerTransferEntity;
import com.hpwtop.modules.ledger.model.form.LedgerTransferDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerTransferForm;
import com.hpwtop.modules.ledger.model.form.LedgerTransferQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerTransferSummary;
import com.hpwtop.modules.ledger.service.LedgerTransferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "账户转账管理")
@HpwtopRestController(value = "/ledger/transfer",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerTransferController {
    private final LedgerTransferService service;

    @Operation(summary = "新增账户转账记录")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerTransferForm form) {
        return R.ok(Map.of("id", service.add(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "修改账户转账记录")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerTransferForm form) {
        service.update(HpwtopSecurityUtil.getCurrentUserId(), form);
        return R.ok();
    }

    @Operation(summary = "批量删除账户转账记录")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody LedgerTransferDeleteForm form) {
        service.delete(HpwtopSecurityUtil.getCurrentUserId(), form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询账户转账详情")
    @GetMapping("/info")
    public R<LedgerTransferEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "查询账户转账列表")
    @PostMapping("/list")
    public R<List<LedgerTransferEntity>> list(@RequestBody(required = false) LedgerTransferQueryForm form) {
        return R.ok(service.list(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "分页查询账户转账记录")
    @PostMapping("/page")
    public R<PageResult<LedgerTransferEntity>> page(@RequestBody(required = false) LedgerTransferQueryForm form) {
        return R.ok(service.page(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "统计当前筛选条件下的转账汇总")
    @PostMapping("/summary")
    public R<LedgerTransferSummary> summary(@RequestBody(required = false) LedgerTransferQueryForm form) {
        return R.ok(service.summary(HpwtopSecurityUtil.getCurrentUserId(), form));
    }
}
