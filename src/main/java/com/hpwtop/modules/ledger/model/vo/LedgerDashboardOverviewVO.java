package com.hpwtop.modules.ledger.model.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LedgerDashboardOverviewVO implements Serializable {
    /** 视图类型：admin=管理首页，personal=个人首页（仅游客用户展示个人首页）。 */
    private String viewType;
    /** 当前登录用户姓名/昵称。 */
    private String currentUserName;
    /** 当前用户角色名称列表。 */
    private List<String> roleNames;
    /** 统计月份（YYYY-MM）。 */
    private String statMonth;

    /** 核心统计 KPI。 */
    private KpiStats kpi;
    /** 近 6 个月收支趋势。 */
    private List<MonthlyTrendItem> monthlyTrend;
    /** 当月每日收支趋势。 */
    private List<DailyTrendItem> dailyTrend;
    /** 支出分类占比（Top 8）。 */
    private List<CategoryStatItem> expenseCategories;
    /** 收入分类占比（Top 6）。 */
    private List<CategoryStatItem> incomeCategories;
    /** 记账录入来源分布（manual/ai_ocr/shortcut/import/recurring）。 */
    private List<SourceStatItem> recordSourceStats;
    /** 心愿状态分布。 */
    private List<WishStatusItem> wishStatusDistribution;
    /** 我的资金账户列表（个人首页重点展示）。 */
    private List<AccountBriefItem> accounts;
    /** 重点心愿列表（个人首页优先/置顶心愿）。 */
    private List<WishBriefItem> featuredWishes;
    /** 用户记账活跃排行（管理首页展示）。 */
    private List<UserRankItem> userRanking;
    /** 最近记账明细（Top 10）。 */
    private List<RecentRecordItem> recentRecords;
    /** AI 能力使用概览（管理首页展示）。 */
    private AiModuleSummary aiSummary;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KpiStats implements Serializable {
        private long totalUserCount;
        private long activeUserCount;
        private long accountCount;
        private BigDecimal totalNetWorth;
        private BigDecimal totalAssets;
        private BigDecimal totalLiabilities;

        private BigDecimal monthExpense;
        private BigDecimal monthIncome;
        private BigDecimal monthNet;
        private BigDecimal lastMonthExpense;
        private BigDecimal lastMonthIncome;

        private long totalRecordCount;
        private long monthRecordCount;
        private long todayRecordCount;

        private long wishTotalCount;
        private long wishInProgressCount;
        private long wishAchievedCount;
        private long wishPriorityCount;
        private BigDecimal wishTargetTotal;
        private BigDecimal wishSavedTotal;

        private long aiTotalCalls;
        private long aiAdoptedCount;
        private long activeReminderCount;
        private long unreadMessageCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthlyTrendItem implements Serializable {
        private String month;
        private BigDecimal expense;
        private BigDecimal income;
        private BigDecimal net;
        private long recordCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DailyTrendItem implements Serializable {
        private String date;
        private BigDecimal expense;
        private BigDecimal income;
        private long recordCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SourceStatItem implements Serializable {
        private String sourceType;
        private String label;
        private long count;
        private BigDecimal amount;
        private BigDecimal ratio;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategoryStatItem implements Serializable {
        private Long categoryId;
        private String categoryName;
        private BigDecimal amount;
        private long count;
        private BigDecimal ratio;
        private String color;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WishStatusItem implements Serializable {
        private Integer status;
        private String label;
        private long count;
        private BigDecimal targetAmount;
        private BigDecimal savedAmount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AccountBriefItem implements Serializable {
        private Long id;
        private String accountName;
        private String institutionName;
        private String subtitle;
        private String badgeText;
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
    public static class WishBriefItem implements Serializable {
        private Long id;
        private String wishName;
        private String coverUrl;
        private String wishTag;
        private String categoryCode;
        private Integer status;
        private Integer priority;
        private Boolean isPriority;
        private Boolean isPinnedHome;
        private BigDecimal targetAmount;
        private BigDecimal savedAmount;
        private BigDecimal progress;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserRankItem implements Serializable {
        private Long userId;
        private String userName;
        private long recordCount;
        private BigDecimal monthExpense;
        private BigDecimal monthIncome;
        private long wishCount;
        private BigDecimal netWorth;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecentRecordItem implements Serializable {
        private Long id;
        private Long userId;
        private String userName;
        private Integer direction;
        private BigDecimal amount;
        private String currencyCode;
        private String categoryName;
        private String accountName;
        private String recordDate;
        private String recordTime;
        private String sourceType;
        private String remark;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AiModuleSummary implements Serializable {
        private long billOcrTotal;
        private long billOcrSuccess;
        private long billOcrAdopted;
        private long wishAiTotal;
        private long wishAiSuccess;
        private long wishAiAdopted;
        private long avgCostMs;
    }
}
