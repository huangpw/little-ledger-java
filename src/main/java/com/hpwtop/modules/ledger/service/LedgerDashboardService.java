package com.hpwtop.modules.ledger.service;

import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO;

public interface LedgerDashboardService {
    /**
     * 获取首页统计看板数据：游客用户返回个人统计（personal），其余所有角色返回全平台管理统计（admin）。
     */
    LedgerDashboardOverviewVO overview(Long operatorId, String month);
}
