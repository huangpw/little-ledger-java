package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO;
import com.hpwtop.modules.ledger.model.vo.LedgerFamilyDashboardVO;
import com.hpwtop.modules.ledger.service.LedgerDashboardService;
import com.hpwtop.modules.ledger.service.impl.LedgerFamilyDashboardServiceImpl;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "首页统计看板")
@HpwtopRestController(value = "/ledger/dashboard")
@RequiredArgsConstructor
public class LedgerDashboardController {
    private final LedgerDashboardService service;
    private final LedgerFamilyDashboardServiceImpl familyDashboardService;

    @Operation(summary = "获取首页统计总览（游客返回个人首页，其余角色返回管理首页）")
    @GetMapping("/overview")
    public R<LedgerDashboardOverviewVO> overview(
        @RequestParam(value = "month", required = false) String month
    ) {
        return R.ok(service.overview(HpwtopSecurityUtil.getCurrentUserId(), month));
    }

    @Operation(summary = "获取家庭账本首页统计总览（聚合家庭所有成员的资产、收支、成员贡献、分类、账户与心愿）")
    @GetMapping("/family-overview")
    public R<LedgerFamilyDashboardVO> familyOverview(
        @RequestParam(value = "ledgerId", required = false) Long ledgerId,
        @RequestParam(value = "month", required = false) String month
    ) {
        return R.ok(familyDashboardService.overview(HpwtopSecurityUtil.getCurrentUserId(), ledgerId, month));
    }
}
