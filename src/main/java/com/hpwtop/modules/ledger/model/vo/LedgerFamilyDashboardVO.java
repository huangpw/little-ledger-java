package com.hpwtop.modules.ledger.model.vo;

import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.CategoryStatItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.DailyTrendItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.MonthlyTrendItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.RecentRecordItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.SourceStatItem;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 家庭账本首页统计总览 VO（聚合家庭所有成员的资产、收支、贡献、分类、账户、心愿与流水）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LedgerFamilyDashboardVO implements Serializable {
    /** 当前用户是否已加入/拥有至少一个家庭账本。 */
    private boolean hasFamilyBook;
    /** 统计月份（YYYY-MM）。 */
    private String statMonth;
    /** 当前展示的家庭账本基础信息。 */
    private FamilyBookMeta book;
    /** 当前用户可切换的所有家庭账本列表。 */
    private List<FamilyBookOption> availableBooks;
    /** 家庭核心统计 KPI。 */
    private FamilyKpi kpi;
    /** 近 6 个月家庭收支与结余趋势。 */
    private List<MonthlyTrendItem> monthlyTrend;
    /** 当月每日家庭收支趋势。 */
    private List<DailyTrendItem> dailyTrend;
    /** 家庭成员收支贡献明细（按本月支出降序）。 */
    private List<FamilyMemberStatItem> memberStats;
    /** 家庭本月支出分类占比 Top 8。 */
    private List<CategoryStatItem> expenseCategories;
    /** 家庭本月收入分类占比 Top 6。 */
    private List<CategoryStatItem> incomeCategories;
    /** 家庭记账录入方式分布。 */
    private List<SourceStatItem> recordSourceStats;
    /** 家庭资金账户分布。 */
    private List<FamilyAccountItem> accounts;
    /** 家庭重点心愿进度墙。 */
    private List<FamilyWishItem> featuredWishes;
    /** 家庭最近记账动态（Top 12，含记账成员姓名）。 */
    private List<RecentRecordItem> recentRecords;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FamilyBookMeta implements Serializable {
        private Long ledgerId;
        private String bookName;
        private String status;
        private String currencyCode;
        private String ownerName;
        private String myRole;
        private long memberCount;
        private long activeMemberCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FamilyBookOption implements Serializable {
        private Long ledgerId;
        private String bookName;
        private String status;
        private String myRole;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FamilyKpi implements Serializable {
        private long memberCount;
        private long activeMemberCount;
        private long accountCount;
        private BigDecimal totalNetWorth;
        private BigDecimal totalAssets;
        private BigDecimal totalLiabilities;

        private BigDecimal monthExpense;
        private BigDecimal monthIncome;
        private BigDecimal monthNet;
        private BigDecimal lastMonthExpense;
        private BigDecimal lastMonthIncome;
        private BigDecimal savingRate;
        private BigDecimal avgExpensePerMember;

        private long monthRecordCount;
        private long todayRecordCount;
        private long totalRecordCount;

        private long wishTotalCount;
        private long wishInProgressCount;
        private long wishAchievedCount;
        private BigDecimal wishTargetTotal;
        private BigDecimal wishSavedTotal;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FamilyMemberStatItem implements Serializable {
        private Long userId;
        private String memberName;
        private String role;
        private Boolean isGuardian;
        private BigDecimal monthExpense;
        private BigDecimal expenseRatio;
        private BigDecimal monthIncome;
        private BigDecimal incomeRatio;
        private BigDecimal monthNet;
        private long monthRecordCount;
        private long totalRecordCount;
        private long accountCount;
        private long wishCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FamilyAccountItem implements Serializable {
        private Long id;
        private String accountName;
        private String ownerName;
        private String institutionName;
        private String subtitle;
        private BigDecimal currentBalance;
        private String currencyCode;
        private String themeColor;
        private Boolean isDefault;
        private Boolean includeInNetWorth;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FamilyWishItem implements Serializable {
        private Long id;
        private String wishName;
        private String ownerName;
        private String coverUrl;
        private Integer status;
        private BigDecimal targetAmount;
        private BigDecimal savedAmount;
        private BigDecimal progress;
        private Boolean isPriority;
        private Boolean isPinnedHome;
    }
}
