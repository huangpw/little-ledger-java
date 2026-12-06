package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerWishAiRecordEntity;
import com.hpwtop.modules.ledger.model.form.LedgerWishAiRecordAdoptForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishAiRecordDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishAiRecordForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishAiRecordQueryForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishAiRecordRecognizeForm;
import com.hpwtop.modules.ledger.model.vo.LedgerWishAiRecordSummary;
import com.hpwtop.modules.ledger.service.LedgerWishAiRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "AI识物记录管理")
@HpwtopRestController(value = "/ledger/wish-ai-record",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerWishAiRecordController {
    private final LedgerWishAiRecordService service;

    @Operation(summary = "新增AI识物记录")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerWishAiRecordForm form) {
        return R.ok(Map.of("id", service.add(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "修改AI识物记录")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerWishAiRecordForm form) {
        service.update(HpwtopSecurityUtil.getCurrentUserId(), form);
        return R.ok();
    }

    @Operation(summary = "批量删除AI识物记录")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody LedgerWishAiRecordDeleteForm form) {
        service.delete(HpwtopSecurityUtil.getCurrentUserId(), form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询AI识物记录详情")
    @GetMapping("/info")
    public R<LedgerWishAiRecordEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "查询AI识物记录列表")
    @PostMapping("/list")
    public R<List<LedgerWishAiRecordEntity>> list(@RequestBody(required = false) LedgerWishAiRecordQueryForm form) {
        return R.ok(service.list(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "分页查询AI识物记录")
    @PostMapping("/page")
    public R<PageResult<LedgerWishAiRecordEntity>> page(@RequestBody(required = false) LedgerWishAiRecordQueryForm form) {
        return R.ok(service.page(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "统计AI识物各状态页签数量及采纳汇总")
    @PostMapping("/summary")
    public R<LedgerWishAiRecordSummary> summary(@RequestBody(required = false) LedgerWishAiRecordQueryForm form) {
        return R.ok(service.summary(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "AI多图识物解析（多张图片综合解析为一份商品数据）")
    @PostMapping("/recognize")
    public R<LedgerWishAiRecordEntity> recognize(@RequestBody LedgerWishAiRecordRecognizeForm form) {
        return R.ok(service.recognize(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "采纳AI识物记录并同步创建心愿商品")
    @PostMapping("/adopt")
    public R<Map<String, Long>> adopt(@RequestBody LedgerWishAiRecordAdoptForm form) {
        return R.ok(Map.of("wishId", service.adopt(HpwtopSecurityUtil.getCurrentUserId(),
            form == null ? null : form.id())));
    }
}
