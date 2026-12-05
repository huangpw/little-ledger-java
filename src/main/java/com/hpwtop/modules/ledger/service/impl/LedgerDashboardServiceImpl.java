package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.modules.base.entity.sys.BaseSysRoleEntity;
import com.hpwtop.modules.base.entity.sys.BaseSysUserEntity;
import com.hpwtop.modules.base.entity.sys.BaseSysUserRoleEntity;
import com.hpwtop.modules.base.mapper.sys.BaseSysRoleMapper;
import com.hpwtop.modules.base.mapper.sys.BaseSysUserMapper;
import com.hpwtop.modules.base.mapper.sys.BaseSysUserRoleMapper;
import com.hpwtop.modules.ledger.mapper.LedgerAccountMapper;
import com.hpwtop.modules.ledger.mapper.LedgerCategoryMapper;
import com.hpwtop.modules.ledger.mapper.LedgerMessageUserMapper;
import com.hpwtop.modules.ledger.mapper.LedgerRecordAiLogMapper;
import com.hpwtop.modules.ledger.mapper.LedgerRecordMapper;
import com.hpwtop.modules.ledger.mapper.LedgerReminderMapper;
import com.hpwtop.modules.ledger.mapper.LedgerWishAiRecordMapper;
import com.hpwtop.modules.ledger.mapper.LedgerWishMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerCategoryEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerMessageUserEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerRecordAiLogEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerRecordEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerReminderEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerWishAiRecordEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerWishEntity;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.AccountBriefItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.AiModuleSummary;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.CategoryStatItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.DailyTrendItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.KpiStats;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.MonthlyTrendItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.RecentRecordItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.SourceStatItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.UserRankItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.WishBriefItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.WishStatusItem;
import com.hpwtop.modules.ledger.service.LedgerDashboardService;
import com.mybatisflex.core.query.QueryWrapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class LedgerDashboardServiceImpl implements LedgerDashboardService {
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter YM_FMT = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final List<String> CHART_PALETTE = List.of(
        "#4165d7", "#10b981", "#f59e0b", "#ef4444", "#8b5cf6", "#06b6d4", "#ec4899", "#64748b"
    );

    private final BaseSysUserMapper sysUserMapper;
    private final BaseSysRoleMapper sysRoleMapper;
    private final BaseSysUserRoleMapper sysUserRoleMapper;
    private final LedgerRecordMapper recordMapper;
    private final LedgerAccountMapper accountMapper;
    private final LedgerCategoryMapper categoryMapper;
    private final LedgerWishMapper wishMapper;
    private final LedgerRecordAiLogMapper recordAiLogMapper;
    private final LedgerWishAiRecordMapper wishAiRecordMapper;
    private final LedgerReminderMapper reminderMapper;
    private final LedgerMessageUserMapper messageUserMapper;

    @Override
    public LedgerDashboardOverviewVO overview(Long operatorId, String month) {
        if (operatorId == null || operatorId <= 0) {
            throw new HpwtopException("未登录", 401);
        }

        YearMonth targetYm = parseYearMonth(month);
        YearMonth prevYm = targetYm.minusMonths(1);
        LocalDate today = LocalDate.now(DEFAULT_ZONE);

        // 1. 解析当前用户与角色：仅「游客用户」展示个人首页，其余所有角色展示管理首页
        List<BaseSysUserEntity> allUsers = safeList(sysUserMapper.selectAll());
        Map<Long, String> userNameMap = new HashMap<>();
        BaseSysUserEntity currentUser = null;
        for (BaseSysUserEntity u : allUsers) {
            if (u.getId() != null) {
                String display = firstNonBlank(u.getNickName(), u.getName(), u.getUsername(), "用户#" + u.getId());
                userNameMap.put(u.getId(), display);
                if (Objects.equals(u.getId(), operatorId)) {
                    currentUser = u;
                }
            }
        }
        String currentUserName = currentUser != null
            ? firstNonBlank(currentUser.getNickName(), currentUser.getName(), currentUser.getUsername(), "用户#" + operatorId)
            : "用户#" + operatorId;

        List<BaseSysRoleEntity> userRoles = loadUserRoles(operatorId);
        List<String> roleNames = userRoles.stream()
            .map(BaseSysRoleEntity::getName)
            .filter(StringUtils::hasText)
            .distinct()
            .toList();
        boolean isGuestPersonal = isGuestOnlyRole(operatorId, userRoles);
        String viewType = isGuestPersonal ? "personal" : "admin";

        // 2. 加载分类映射
        List<LedgerCategoryEntity> allCategories = safeList(categoryMapper.selectListByQuery(
            QueryWrapper.create().eq(LedgerCategoryEntity::getIsDeleted, false)
        ));
        Map<Long, LedgerCategoryEntity> categoryMap = new HashMap<>();
        for (LedgerCategoryEntity c : allCategories) {
            if (c.getId() != null) {
                categoryMap.put(c.getId(), c);
            }
        }

        // 3. 按视图类型加载核心业务数据（personal 仅查本人，admin 统计全平台所有人员）
        QueryWrapper accountQ = QueryWrapper.create()
            .eq(LedgerAccountEntity::getIsDeleted, false)
            .eq(LedgerAccountEntity::getStatus, 1);
        QueryWrapper recordQ = QueryWrapper.create()
            .eq(LedgerRecordEntity::getIsDeleted, false);
        QueryWrapper wishQ = QueryWrapper.create()
            .eq(LedgerWishEntity::getIsDeleted, false);
        QueryWrapper billAiQ = QueryWrapper.create()
            .eq(LedgerRecordAiLogEntity::getIsDeleted, false);
        QueryWrapper wishAiQ = QueryWrapper.create()
            .eq(LedgerWishAiRecordEntity::getIsDeleted, false);
        QueryWrapper reminderQ = QueryWrapper.create()
            .eq(LedgerReminderEntity::getIsDeleted, false)
            .eq(LedgerReminderEntity::getIsEnabled, true);
        QueryWrapper msgQ = QueryWrapper.create()
            .eq(LedgerMessageUserEntity::getIsDeleted, false)
            .eq(LedgerMessageUserEntity::getIsRead, false);

        if (isGuestPersonal) {
            var bookScope = com.hpwtop.modules.ledger.security.LedgerBookScope.current();
            if (bookScope == null || bookScope.personal()) {
                accountQ.eq(LedgerAccountEntity::getUserId, operatorId);
                recordQ.eq(LedgerRecordEntity::getUserId, operatorId);
                wishQ.eq(LedgerWishEntity::getUserId, operatorId);
            }
            billAiQ.eq(LedgerRecordAiLogEntity::getUserId, operatorId);
            wishAiQ.eq(LedgerWishAiRecordEntity::getUserId, operatorId);
            reminderQ.eq(LedgerReminderEntity::getUserId, operatorId);
            msgQ.eq(LedgerMessageUserEntity::getUserId, operatorId);
        }

        List<LedgerAccountEntity> accounts = safeList(accountMapper.selectListByQuery(accountQ));
        List<LedgerRecordEntity> records = safeList(recordMapper.selectListByQuery(recordQ));
        List<LedgerWishEntity> wishes = safeList(wishMapper.selectListByQuery(wishQ));
        List<LedgerRecordAiLogEntity> billAiLogs = safeList(recordAiLogMapper.selectListByQuery(billAiQ));
        List<LedgerWishAiRecordEntity> wishAiLogs = safeList(wishAiRecordMapper.selectListByQuery(wishAiQ));
        long activeReminderCount = reminderMapper.selectCountByQuery(reminderQ);
        long unreadMessageCount = messageUserMapper.selectCountByQuery(msgQ);

        Map<Long, String> accountNameMap = new HashMap<>();
        for (LedgerAccountEntity a : accounts) {
            if (a.getId() != null) {
                accountNameMap.put(a.getId(), firstNonBlank(a.getAccountName(), "账户#" + a.getId()));
            }
        }

        // 4. 账户与净资产统计
        BigDecimal totalAssets = BigDecimal.ZERO;
        BigDecimal totalLiabilities = BigDecimal.ZERO;
        BigDecimal totalNetWorth = BigDecimal.ZERO;
        Map<Long, BigDecimal> userNetWorthMap = new HashMap<>();
        for (LedgerAccountEntity a : accounts) {
            BigDecimal bal = nz(a.getCurrentBalance());
            if (Boolean.TRUE.equals(a.getIncludeInNetWorth())) {
                totalNetWorth = totalNetWorth.add(bal);
                if (bal.signum() >= 0) {
                    totalAssets = totalAssets.add(bal);
                } else {
                    totalLiabilities = totalLiabilities.add(bal.abs());
                }
                if (a.getUserId() != null) {
                    userNetWorthMap.merge(a.getUserId(), bal, BigDecimal::add);
                }
            }
        }

        // 5. 记账流水统计（本月、上月、今日、近 6 月趋势、分类占比、用户活跃排行）
        BigDecimal monthExpense = BigDecimal.ZERO;
        BigDecimal monthIncome = BigDecimal.ZERO;
        BigDecimal lastMonthExpense = BigDecimal.ZERO;
        BigDecimal lastMonthIncome = BigDecimal.ZERO;
        long monthRecordCount = 0;
        long todayRecordCount = 0;
        Set<Long> monthActiveUsers = new HashSet<>();

        // 近 6 个月桶
        LinkedHashMap<YearMonth, TrendBucket> trendBuckets = new LinkedHashMap<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = targetYm.minusMonths(i);
            trendBuckets.put(ym, new TrendBucket(ym.format(YM_FMT)));
        }

        // 当月每日收支桶
        LinkedHashMap<LocalDate, TrendBucket> dailyBuckets = new LinkedHashMap<>();
        int daysInMonth = targetYm.lengthOfMonth();
        for (int day = 1; day <= daysInMonth; day++) {
            LocalDate d = targetYm.atDay(day);
            dailyBuckets.put(d, new TrendBucket(String.format("%02d-%02d", d.getMonthValue(), d.getDayOfMonth())));
        }

        Map<Long, CatBucket> monthExpenseCats = new HashMap<>();
        Map<Long, CatBucket> monthIncomeCats = new HashMap<>();
        Map<Long, CatBucket> allExpenseCats = new HashMap<>();
        Map<Long, UserBucket> userBuckets = new HashMap<>();
        Map<String, SourceBucket> sourceBuckets = new LinkedHashMap<>();

        for (LedgerRecordEntity r : records) {
            LocalDate rd = resolveRecordDate(r);
            BigDecimal amt = nz(r.getAmount());
            boolean include = !Boolean.FALSE.equals(r.getIncludeInTotal());
            boolean isExp = Integer.valueOf(1).equals(r.getDirection());
            boolean isInc = Integer.valueOf(2).equals(r.getDirection());
            YearMonth rYm = rd != null ? YearMonth.from(rd) : null;

            if (rd != null && rd.equals(today)) {
                todayRecordCount++;
            }

            if (r.getUserId() != null) {
                UserBucket ub = userBuckets.computeIfAbsent(r.getUserId(), k -> new UserBucket(k));
                ub.recordCount++;
                if (targetYm.equals(rYm) && include) {
                    if (isExp) ub.monthExpense = ub.monthExpense.add(amt);
                    if (isInc) ub.monthIncome = ub.monthIncome.add(amt);
                }
            }

            if (rYm != null && trendBuckets.containsKey(rYm)) {
                TrendBucket tb = trendBuckets.get(rYm);
                tb.recordCount++;
                if (include) {
                    if (isExp) tb.expense = tb.expense.add(amt);
                    if (isInc) tb.income = tb.income.add(amt);
                }
            }

            String srcKey = firstNonBlank(r.getSourceType(), "manual").toLowerCase(Locale.ROOT);
            SourceBucket sb = sourceBuckets.computeIfAbsent(srcKey, SourceBucket::new);
            sb.count++;
            sb.amount = sb.amount.add(amt);

            if (targetYm.equals(rYm)) {
                monthRecordCount++;
                if (r.getUserId() != null) {
                    monthActiveUsers.add(r.getUserId());
                }
                if (rd != null && dailyBuckets.containsKey(rd)) {
                    TrendBucket db = dailyBuckets.get(rd);
                    db.recordCount++;
                    if (include) {
                        if (isExp) db.expense = db.expense.add(amt);
                        if (isInc) db.income = db.income.add(amt);
                    }
                }
                if (include) {
                    if (isExp) {
                        monthExpense = monthExpense.add(amt);
                        accumulateCategory(monthExpenseCats, r.getCategoryId(), amt);
                    } else if (isInc) {
                        monthIncome = monthIncome.add(amt);
                        accumulateCategory(monthIncomeCats, r.getCategoryId(), amt);
                    }
                }
            } else if (prevYm.equals(rYm) && include) {
                if (isExp) lastMonthExpense = lastMonthExpense.add(amt);
                if (isInc) lastMonthIncome = lastMonthIncome.add(amt);
            }

            if (include && isExp) {
                accumulateCategory(allExpenseCats, r.getCategoryId(), amt);
            }
        }

        // 6. 心愿统计与状态分布
        long wishInProgressCount = 0;
        long wishAchievedCount = 0;
        long wishPriorityCount = 0;
        BigDecimal wishTargetTotal = BigDecimal.ZERO;
        BigDecimal wishSavedTotal = BigDecimal.ZERO;

        Map<Integer, WishStatusBucket> wishStatusMap = new LinkedHashMap<>();
        wishStatusMap.put(1, new WishStatusBucket(1, "想要"));
        wishStatusMap.put(2, new WishStatusBucket(2, "对比中"));
        wishStatusMap.put(3, new WishStatusBucket(3, "进行中"));
        wishStatusMap.put(4, new WishStatusBucket(4, "已存满"));
        wishStatusMap.put(5, new WishStatusBucket(5, "已圆梦"));
        wishStatusMap.put(6, new WishStatusBucket(6, "已取消"));

        for (LedgerWishEntity w : wishes) {
            int st = w.getStatus() != null ? w.getStatus() : 1;
            BigDecimal target = nz(w.getTargetAmount());
            BigDecimal saved = nz(w.getSavedAmount());
            if (st != 6) {
                wishTargetTotal = wishTargetTotal.add(target);
                wishSavedTotal = wishSavedTotal.add(saved);
            }
            if (st == 1 || st == 2 || st == 3 || st == 4) {
                wishInProgressCount++;
            }
            if (st == 5) {
                wishAchievedCount++;
            }
            if (Boolean.TRUE.equals(w.getIsPriority())) {
                wishPriorityCount++;
            }
            WishStatusBucket wb = wishStatusMap.get(st);
            if (wb != null) {
                wb.count++;
                wb.targetAmount = wb.targetAmount.add(target);
                wb.savedAmount = wb.savedAmount.add(saved);
            }
            if (w.getUserId() != null) {
                userBuckets.computeIfAbsent(w.getUserId(), k -> new UserBucket(k)).wishCount++;
            }
        }

        // 7. AI 识图与识物统计
        long billAiTotal = billAiLogs.size();
        long billAiSuccess = billAiLogs.stream().filter(l -> Integer.valueOf(1).equals(l.getRecognizeStatus())).count();
        long billAiAdopted = billAiLogs.stream().filter(l -> Boolean.TRUE.equals(l.getIsAdopted())).count();
        long wishAiTotal = wishAiLogs.size();
        long wishAiSuccess = wishAiLogs.stream().filter(l -> Integer.valueOf(1).equals(l.getRecognizeStatus())).count();
        long wishAiAdopted = wishAiLogs.stream().filter(l -> Boolean.TRUE.equals(l.getIsAdopted())).count();

        long totalCostSum = 0;
        long totalCostCount = 0;
        for (LedgerRecordAiLogEntity l : billAiLogs) {
            if (l.getCostMs() != null && l.getCostMs() > 0) {
                totalCostSum += l.getCostMs();
                totalCostCount++;
            }
        }
        for (LedgerWishAiRecordEntity l : wishAiLogs) {
            if (l.getCostMs() != null && l.getCostMs() > 0) {
                totalCostSum += l.getCostMs();
                totalCostCount++;
            }
        }
        long avgCostMs = totalCostCount > 0 ? Math.round((double) totalCostSum / totalCostCount) : 0L;

        // 8. 组装趋势、分类、心愿、账户、排行、最近流水
        List<MonthlyTrendItem> monthlyTrend = trendBuckets.values().stream()
            .map(b -> MonthlyTrendItem.builder()
                .month(b.month)
                .expense(scale2(b.expense))
                .income(scale2(b.income))
                .net(scale2(b.income.subtract(b.expense)))
                .recordCount(b.recordCount)
                .build())
            .toList();

        List<DailyTrendItem> dailyTrend = dailyBuckets.values().stream()
            .map(b -> DailyTrendItem.builder()
                .date(b.month)
                .expense(scale2(b.expense))
                .income(scale2(b.income))
                .recordCount(b.recordCount)
                .build())
            .toList();

        long totalSrcCount = records.size();
        List<SourceStatItem> recordSourceStats = sourceBuckets.values().stream()
            .sorted(Comparator.comparingLong((SourceBucket b) -> b.count).reversed())
            .map(b -> SourceStatItem.builder()
                .sourceType(b.sourceType)
                .label(sourceTypeLabel(b.sourceType))
                .count(b.count)
                .amount(scale2(b.amount))
                .ratio(totalSrcCount > 0
                    ? BigDecimal.valueOf(b.count * 100.0 / totalSrcCount).setScale(1, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO)
                .build())
            .toList();

        // 若本月暂无支出，则回退展示历史支出分类分布，避免图表空白
        Map<Long, CatBucket> effectiveExpenseCats = monthExpenseCats.isEmpty() ? allExpenseCats : monthExpenseCats;
        List<CategoryStatItem> expenseCategories = buildCategoryStats(effectiveExpenseCats, categoryMap, 8);
        List<CategoryStatItem> incomeCategories = buildCategoryStats(monthIncomeCats, categoryMap, 6);

        List<WishStatusItem> wishStatusDistribution = wishStatusMap.values().stream()
            .map(b -> WishStatusItem.builder()
                .status(b.status)
                .label(b.label)
                .count(b.count)
                .targetAmount(scale2(b.targetAmount))
                .savedAmount(scale2(b.savedAmount))
                .build())
            .toList();

        List<AccountBriefItem> accountBriefs = accounts.stream()
            .sorted(Comparator
                .comparing((LedgerAccountEntity a) -> !Boolean.TRUE.equals(a.getIsDefault()))
                .thenComparing(a -> a.getSortOrder() == null ? 9999 : a.getSortOrder())
                .thenComparing(LedgerAccountEntity::getId))
            .limit(8)
            .map(a -> AccountBriefItem.builder()
                .id(a.getId())
                .accountName(a.getAccountName())
                .institutionName(a.getInstitutionName())
                .subtitle(a.getSubtitle())
                .badgeText(a.getBadgeText())
                .currentBalance(scale2(nz(a.getCurrentBalance())))
                .currencyCode(firstNonBlank(a.getCurrencyCode(), "CNY"))
                .themeColor(firstNonBlank(a.getThemeColor(), "#4165d7"))
                .isDefault(Boolean.TRUE.equals(a.getIsDefault()))
                .includeInNetWorth(Boolean.TRUE.equals(a.getIncludeInNetWorth()))
                .build())
            .toList();

        List<WishBriefItem> featuredWishes = wishes.stream()
            .filter(w -> !Integer.valueOf(6).equals(w.getStatus()))
            .sorted(Comparator
                .comparing((LedgerWishEntity w) -> !Boolean.TRUE.equals(w.getIsPriority()))
                .thenComparing(w -> !Boolean.TRUE.equals(w.getIsPinnedHome()))
                .thenComparing(w -> Integer.valueOf(5).equals(w.getStatus()))
                .thenComparing(w -> w.getPriority() == null ? 2 : w.getPriority())
                .thenComparing(w -> w.getSortOrder() == null ? 0 : w.getSortOrder()))
            .limit(6)
            .map(w -> {
                BigDecimal target = nz(w.getTargetAmount());
                BigDecimal saved = nz(w.getSavedAmount());
                BigDecimal progress = target.signum() > 0
                    ? saved.multiply(BigDecimal.valueOf(100)).divide(target, 1, RoundingMode.HALF_UP)
                        .min(BigDecimal.valueOf(100))
                    : BigDecimal.ZERO;
                return WishBriefItem.builder()
                    .id(w.getId())
                    .wishName(w.getWishName())
                    .coverUrl(w.getCoverUrl())
                    .wishTag(w.getWishTag())
                    .categoryCode(w.getCategoryCode())
                    .status(w.getStatus())
                    .priority(w.getPriority())
                    .isPriority(Boolean.TRUE.equals(w.getIsPriority()))
                    .isPinnedHome(Boolean.TRUE.equals(w.getIsPinnedHome()))
                    .targetAmount(scale2(target))
                    .savedAmount(scale2(saved))
                    .progress(progress)
                    .build();
            })
            .toList();

        List<UserRankItem> userRanking = isGuestPersonal
            ? List.of()
            : userBuckets.values().stream()
                .sorted(Comparator
                    .comparingLong((UserBucket b) -> b.recordCount).reversed()
                    .thenComparing((UserBucket b) -> b.monthExpense.add(b.monthIncome), Comparator.reverseOrder()))
                .limit(10)
                .map(b -> UserRankItem.builder()
                    .userId(b.userId)
                    .userName(userNameMap.getOrDefault(b.userId, "用户#" + b.userId))
                    .recordCount(b.recordCount)
                    .monthExpense(scale2(b.monthExpense))
                    .monthIncome(scale2(b.monthIncome))
                    .wishCount(b.wishCount)
                    .netWorth(scale2(userNetWorthMap.getOrDefault(b.userId, BigDecimal.ZERO)))
                    .build())
                .toList();

        List<RecentRecordItem> recentRecords = records.stream()
            .sorted(Comparator
                .comparing((LedgerRecordEntity r) -> r.getRecordTime() != null
                    ? r.getRecordTime().toInstant().toEpochMilli()
                    : (r.getRecordDate() != null ? r.getRecordDate().atStartOfDay(DEFAULT_ZONE).toInstant().toEpochMilli() : 0L))
                .reversed()
                .thenComparing(LedgerRecordEntity::getId, Comparator.reverseOrder()))
            .limit(10)
            .map(r -> {
                LedgerCategoryEntity cat = r.getCategoryId() != null ? categoryMap.get(r.getCategoryId()) : null;
                return RecentRecordItem.builder()
                    .id(r.getId())
                    .userId(r.getUserId())
                    .userName(r.getUserId() != null ? userNameMap.getOrDefault(r.getUserId(), "用户#" + r.getUserId()) : "-")
                    .direction(r.getDirection())
                    .amount(scale2(nz(r.getAmount())))
                    .currencyCode(firstNonBlank(r.getCurrencyCode(), "CNY"))
                    .categoryName(cat != null ? cat.getCategoryName() : "未分类")
                    .accountName(r.getAccountId() != null ? accountNameMap.getOrDefault(r.getAccountId(), "-") : "-")
                    .recordDate(r.getRecordDate() != null ? r.getRecordDate().format(DATE_FMT) : "")
                    .recordTime(r.getRecordTime() != null
                        ? r.getRecordTime().atZoneSameInstant(DEFAULT_ZONE).format(DT_FMT)
                        : (r.getRecordDate() != null ? r.getRecordDate().format(DATE_FMT) : ""))
                    .sourceType(firstNonBlank(r.getSourceType(), "manual"))
                    .remark(r.getRemark() != null ? r.getRemark() : "")
                    .build();
            })
            .toList();

        KpiStats kpi = KpiStats.builder()
            .totalUserCount(allUsers.size())
            .activeUserCount(monthActiveUsers.size())
            .accountCount(accounts.size())
            .totalNetWorth(scale2(totalNetWorth))
            .totalAssets(scale2(totalAssets))
            .totalLiabilities(scale2(totalLiabilities))
            .monthExpense(scale2(monthExpense))
            .monthIncome(scale2(monthIncome))
            .monthNet(scale2(monthIncome.subtract(monthExpense)))
            .lastMonthExpense(scale2(lastMonthExpense))
            .lastMonthIncome(scale2(lastMonthIncome))
            .totalRecordCount(records.size())
            .monthRecordCount(monthRecordCount)
            .todayRecordCount(todayRecordCount)
            .wishTotalCount(wishes.size())
            .wishInProgressCount(wishInProgressCount)
            .wishAchievedCount(wishAchievedCount)
            .wishPriorityCount(wishPriorityCount)
            .wishTargetTotal(scale2(wishTargetTotal))
            .wishSavedTotal(scale2(wishSavedTotal))
            .aiTotalCalls(billAiTotal + wishAiTotal)
            .aiAdoptedCount(billAiAdopted + wishAiAdopted)
            .activeReminderCount(activeReminderCount)
            .unreadMessageCount(unreadMessageCount)
            .build();

        AiModuleSummary aiSummary = AiModuleSummary.builder()
            .billOcrTotal(billAiTotal)
            .billOcrSuccess(billAiSuccess)
            .billOcrAdopted(billAiAdopted)
            .wishAiTotal(wishAiTotal)
            .wishAiSuccess(wishAiSuccess)
            .wishAiAdopted(wishAiAdopted)
            .avgCostMs(avgCostMs)
            .build();

        return LedgerDashboardOverviewVO.builder()
            .viewType(viewType)
            .currentUserName(currentUserName)
            .roleNames(roleNames)
            .statMonth(targetYm.format(YM_FMT))
            .kpi(kpi)
            .monthlyTrend(monthlyTrend)
            .dailyTrend(dailyTrend)
            .expenseCategories(expenseCategories)
            .incomeCategories(incomeCategories)
            .recordSourceStats(recordSourceStats)
            .wishStatusDistribution(wishStatusDistribution)
            .accounts(accountBriefs)
            .featuredWishes(featuredWishes)
            .userRanking(userRanking)
            .recentRecords(recentRecords)
            .aiSummary(aiSummary)
            .build();
    }

    private List<BaseSysRoleEntity> loadUserRoles(Long userId) {
        List<BaseSysUserRoleEntity> links = safeList(sysUserRoleMapper.selectListByQuery(
            QueryWrapper.create().eq(BaseSysUserRoleEntity::getUserId, userId)
        ));
        List<Long> roleIds = links.stream()
            .map(BaseSysUserRoleEntity::getRoleId)
            .filter(Objects::nonNull)
            .distinct()
            .toList();
        if (roleIds.isEmpty()) {
            return List.of();
        }
        return safeList(sysRoleMapper.selectListByQuery(
            QueryWrapper.create().in(BaseSysRoleEntity::getId, roleIds)
        ));
    }

    /**
     * 角色规则：仅角色为「游客用户」（名称包含“游客”或标签为 guest/visitor/tourist/youke）展示个人首页；
     * 其余所有角色（及超级管理员 ID=1）均展示管理首页。
     */
    private boolean isGuestOnlyRole(Long userId, List<BaseSysRoleEntity> roles) {
        if (Objects.equals(userId, 1L) || roles == null || roles.isEmpty()) {
            return false;
        }
        return roles.stream().allMatch(this::isGuestRole);
    }

    private boolean isGuestRole(BaseSysRoleEntity role) {
        String name = role.getName() != null ? role.getName().strip() : "";
        String label = role.getLabel() != null ? role.getLabel().strip().toLowerCase(Locale.ROOT) : "";
        return name.contains("游客")
            || label.equals("guest")
            || label.equals("visitor")
            || label.equals("tourist")
            || label.equals("youke")
            || label.contains("guest");
    }

    private YearMonth parseYearMonth(String raw) {
        if (StringUtils.hasText(raw)) {
            try {
                return YearMonth.parse(raw.strip(), YM_FMT);
            } catch (Exception ignored) {
            }
        }
        return YearMonth.now(DEFAULT_ZONE);
    }

    private LocalDate resolveRecordDate(LedgerRecordEntity r) {
        if (r.getRecordDate() != null) {
            return r.getRecordDate();
        }
        if (r.getRecordTime() != null) {
            return r.getRecordTime().atZoneSameInstant(DEFAULT_ZONE).toLocalDate();
        }
        return null;
    }

    private void accumulateCategory(Map<Long, CatBucket> map, Long categoryId, BigDecimal amount) {
        Long key = categoryId != null ? categoryId : 0L;
        CatBucket bucket = map.computeIfAbsent(key, CatBucket::new);
        bucket.amount = bucket.amount.add(amount);
        bucket.count++;
    }

    private List<CategoryStatItem> buildCategoryStats(
        Map<Long, CatBucket> bucketMap,
        Map<Long, LedgerCategoryEntity> categoryMap,
        int limit
    ) {
        BigDecimal total = bucketMap.values().stream()
            .map(b -> b.amount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<CatBucket> sorted = bucketMap.values().stream()
            .sorted(Comparator.comparing((CatBucket b) -> b.amount).reversed())
            .limit(limit)
            .toList();
        List<CategoryStatItem> list = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            CatBucket b = sorted.get(i);
            LedgerCategoryEntity cat = categoryMap.get(b.categoryId);
            String name = cat != null && StringUtils.hasText(cat.getCategoryName())
                ? cat.getCategoryName()
                : "其他分类";
            String color = cat != null && StringUtils.hasText(cat.getIconColor())
                ? cat.getIconColor()
                : CHART_PALETTE.get(i % CHART_PALETTE.size());
            BigDecimal ratio = total.signum() > 0
                ? b.amount.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
            list.add(CategoryStatItem.builder()
                .categoryId(b.categoryId)
                .categoryName(name)
                .amount(scale2(b.amount))
                .count(b.count)
                .ratio(ratio)
                .color(color)
                .build());
        }
        return list;
    }

    private <T> List<T> safeList(List<T> list) {
        return list != null ? list : List.of();
    }

    private BigDecimal nz(BigDecimal val) {
        return val != null ? val : BigDecimal.ZERO;
    }

    private BigDecimal scale2(BigDecimal val) {
        return nz(val).setScale(2, RoundingMode.HALF_UP);
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (StringUtils.hasText(v)) {
                return v.strip();
            }
        }
        return "";
    }

    private static class TrendBucket {
        final String month;
        BigDecimal expense = BigDecimal.ZERO;
        BigDecimal income = BigDecimal.ZERO;
        long recordCount;

        TrendBucket(String month) {
            this.month = month;
        }
    }

    private static class CatBucket {
        final Long categoryId;
        BigDecimal amount = BigDecimal.ZERO;
        long count;

        CatBucket(Long categoryId) {
            this.categoryId = categoryId;
        }
    }

    private static class WishStatusBucket {
        final Integer status;
        final String label;
        long count;
        BigDecimal targetAmount = BigDecimal.ZERO;
        BigDecimal savedAmount = BigDecimal.ZERO;

        WishStatusBucket(Integer status, String label) {
            this.status = status;
            this.label = label;
        }
    }

    private String sourceTypeLabel(String code) {
        if (code == null) return "手动记账";
        return switch (code) {
            case "ai_ocr" -> "AI识图记账";
            case "shortcut" -> "快捷记账";
            case "import" -> "批量导入";
            case "recurring" -> "周期记账";
            default -> "手动记账";
        };
    }

    private static class SourceBucket {
        final String sourceType;
        long count;
        BigDecimal amount = BigDecimal.ZERO;

        SourceBucket(String sourceType) {
            this.sourceType = sourceType;
        }
    }

    private static class UserBucket {
        final Long userId;
        long recordCount;
        long wishCount;
        BigDecimal monthExpense = BigDecimal.ZERO;
        BigDecimal monthIncome = BigDecimal.ZERO;

        UserBucket(Long userId) {
            this.userId = userId;
        }
    }
}
