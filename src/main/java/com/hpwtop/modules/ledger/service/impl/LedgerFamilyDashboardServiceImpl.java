package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.modules.base.entity.sys.BaseSysUserEntity;
import com.hpwtop.modules.base.mapper.sys.BaseSysUserMapper;
import com.hpwtop.modules.ledger.mapper.LedgerAccountMapper;
import com.hpwtop.modules.ledger.mapper.LedgerCategoryMapper;
import com.hpwtop.modules.ledger.mapper.LedgerRecordMapper;
import com.hpwtop.modules.ledger.mapper.LedgerWishMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerCategoryEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerRecordEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerWishEntity;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.CategoryStatItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.DailyTrendItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.MonthlyTrendItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.RecentRecordItem;
import com.hpwtop.modules.ledger.model.vo.LedgerDashboardOverviewVO.SourceStatItem;
import com.hpwtop.modules.ledger.model.vo.LedgerFamilyDashboardVO;
import com.hpwtop.modules.ledger.model.vo.LedgerFamilyDashboardVO.FamilyAccountItem;
import com.hpwtop.modules.ledger.model.vo.LedgerFamilyDashboardVO.FamilyBookMeta;
import com.hpwtop.modules.ledger.model.vo.LedgerFamilyDashboardVO.FamilyBookOption;
import com.hpwtop.modules.ledger.model.vo.LedgerFamilyDashboardVO.FamilyKpi;
import com.hpwtop.modules.ledger.model.vo.LedgerFamilyDashboardVO.FamilyMemberStatItem;
import com.hpwtop.modules.ledger.model.vo.LedgerFamilyDashboardVO.FamilyWishItem;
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
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 家庭账本首页统计聚合服务（统计家庭账本中所有成员的资产、收支、成员贡献、分类、账户与心愿）
 */
@Service
@RequiredArgsConstructor
public class LedgerFamilyDashboardServiceImpl {
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter YM_FMT = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final List<String> CHART_PALETTE = List.of(
        "#006a42", "#4165d7", "#f59e0b", "#ef4444", "#8b5cf6", "#06b6d4", "#ec4899", "#64748b"
    );

    private final JdbcTemplate jdbc;
    private final BaseSysUserMapper sysUserMapper;
    private final LedgerAccountMapper accountMapper;
    private final LedgerRecordMapper recordMapper;
    private final LedgerCategoryMapper categoryMapper;
    private final LedgerWishMapper wishMapper;

    public LedgerFamilyDashboardVO overview(Long operatorId, Long requestedLedgerId, String month) {
        if (operatorId == null || operatorId <= 0) {
            throw new HpwtopException("未登录", 401);
        }

        YearMonth targetYm = parseMonth(month);
        String statMonth = targetYm.format(YM_FMT);

        // 1. 查询当前用户所属的全部家庭账本
        List<Map<String, Object>> myFamilyBooks = jdbc.queryForList(
            "SELECT b.id, b.name, b.status, COALESCE(b.currency_code, 'CNY') AS currency_code, "
                + "b.owner_id, m.role "
                + "FROM ledger_book b "
                + "JOIN ledger_family_member m ON m.ledger_id = b.id "
                + "WHERE m.user_id = ? AND m.status = 'active' AND m.approval_status = 'approved' "
                + "AND b.book_type = 'family' "
                + "ORDER BY CASE WHEN b.status = 'active' THEN 0 ELSE 1 END, b.updated_at DESC, b.id DESC",
            operatorId
        );

        if (myFamilyBooks.isEmpty()) {
            return LedgerFamilyDashboardVO.builder()
                .hasFamilyBook(false)
                .statMonth(statMonth)
                .availableBooks(List.of())
                .monthlyTrend(List.of())
                .dailyTrend(List.of())
                .memberStats(List.of())
                .expenseCategories(List.of())
                .incomeCategories(List.of())
                .recordSourceStats(List.of())
                .accounts(List.of())
                .featuredWishes(List.of())
                .recentRecords(List.of())
                .build();
        }

        List<FamilyBookOption> availableBooks = new ArrayList<>();
        Map<String, Object> selectedBook = null;
        for (Map<String, Object> row : myFamilyBooks) {
            long id = ((Number) row.get("id")).longValue();
            availableBooks.add(FamilyBookOption.builder()
                .ledgerId(id)
                .bookName(Objects.toString(row.get("name"), "家庭账本"))
                .status(Objects.toString(row.get("status"), "active"))
                .myRole(Objects.toString(row.get("role"), "viewer"))
                .build());
            if (requestedLedgerId != null && requestedLedgerId.equals(id)) {
                selectedBook = row;
            }
        }
        if (selectedBook == null) {
            if (requestedLedgerId != null) {
                throw new HpwtopException("无权访问该家庭账本或账本不存在", 403);
            }
            selectedBook = myFamilyBooks.get(0);
        }

        long ledgerId = ((Number) selectedBook.get("id")).longValue();
        String bookName = Objects.toString(selectedBook.get("name"), "家庭账本");
        String bookStatus = Objects.toString(selectedBook.get("status"), "active");
        String currencyCode = Objects.toString(selectedBook.get("currency_code"), "CNY");
        long ownerId = ((Number) selectedBook.get("owner_id")).longValue();
        String myRole = Objects.toString(selectedBook.get("role"), "viewer");

        // 2. 加载家庭成员列表
        List<Map<String, Object>> memberRows = jdbc.queryForList(
            "SELECT m.user_id, m.role, COALESCE(m.is_guardian, false) AS is_guardian, "
                + "COALESCE(NULLIF(u.nick_name, ''), NULLIF(u.name, ''), u.username, '成员#' || m.user_id) AS display_name "
                + "FROM ledger_family_member m "
                + "LEFT JOIN base_sys_user u ON u.id = m.user_id "
                + "WHERE m.ledger_id = ? AND m.status = 'active' AND m.approval_status = 'approved' "
                + "ORDER BY CASE m.role WHEN 'owner' THEN 0 WHEN 'admin' THEN 1 WHEN 'editor' THEN 2 ELSE 3 END, m.id ASC",
            ledgerId
        );

        Map<Long, String> userNameMap = new HashMap<>();
        for (Map<String, Object> m : memberRows) {
            long uid = ((Number) m.get("user_id")).longValue();
            userNameMap.put(uid, Objects.toString(m.get("display_name"), "成员#" + uid));
        }
        String ownerName = userNameMap.getOrDefault(ownerId, resolveUserName(ownerId, userNameMap));

        // 3. 加载该家庭账本下的全部账户、流水、分类、心愿
        List<LedgerAccountEntity> accounts = accountMapper.selectListByQuery(QueryWrapper.create()
            .eq(LedgerAccountEntity::getLedgerId, ledgerId)
            .eq(LedgerAccountEntity::getIsDeleted, false)
            .orderBy(LedgerAccountEntity::getSortOrder, true)
            .orderBy(LedgerAccountEntity::getId, true));

        List<LedgerRecordEntity> allRecords = recordMapper.selectListByQuery(QueryWrapper.create()
            .eq(LedgerRecordEntity::getLedgerId, ledgerId)
            .eq(LedgerRecordEntity::getIsDeleted, false)
            .orderBy(LedgerRecordEntity::getRecordTime, false)
            .orderBy(LedgerRecordEntity::getId, false));

        List<LedgerWishEntity> wishes = wishMapper.selectListByQuery(QueryWrapper.create()
            .eq(LedgerWishEntity::getLedgerId, ledgerId)
            .eq(LedgerWishEntity::getIsDeleted, false)
            .orderBy(LedgerWishEntity::getIsPinnedHome, false)
            .orderBy(LedgerWishEntity::getIsPriority, false)
            .orderBy(LedgerWishEntity::getId, false));

        Map<Long, LedgerCategoryEntity> categoryMap = loadCategoryMap(allRecords);
        Map<Long, LedgerAccountEntity> accountMap = new HashMap<>();
        for (LedgerAccountEntity a : accounts) {
            accountMap.put(a.getId(), a);
        }

        // 补齐非当前在组历史成员姓名（如曾经记账后退出的成员）
        Set<Long> missingUserIds = new HashSet<>();
        for (LedgerAccountEntity a : accounts) {
            if (a.getUserId() != null && !userNameMap.containsKey(a.getUserId())) {
                missingUserIds.add(a.getUserId());
            }
        }
        for (LedgerRecordEntity r : allRecords) {
            if (r.getUserId() != null && !userNameMap.containsKey(r.getUserId())) {
                missingUserIds.add(r.getUserId());
            }
        }
        for (LedgerWishEntity w : wishes) {
            if (w.getUserId() != null && !userNameMap.containsKey(w.getUserId())) {
                missingUserIds.add(w.getUserId());
            }
        }
        if (!missingUserIds.isEmpty()) {
            List<BaseSysUserEntity> extras = sysUserMapper.selectListByIds(missingUserIds);
            for (BaseSysUserEntity u : extras) {
                if (u != null && u.getId() != null) {
                    String n = StringUtils.hasText(u.getNickName()) ? u.getNickName()
                        : (StringUtils.hasText(u.getName()) ? u.getName() : u.getUsername());
                    userNameMap.put(u.getId(), StringUtils.hasText(n) ? n : "用户#" + u.getId());
                }
            }
        }

        // 4. 计算资产 KPI
        BigDecimal totalAssets = BigDecimal.ZERO;
        BigDecimal totalLiabilities = BigDecimal.ZERO;
        BigDecimal totalNetWorth = BigDecimal.ZERO;
        Map<Long, Long> memberAccountCount = new HashMap<>();
        for (LedgerAccountEntity acc : accounts) {
            if (acc.getUserId() != null) {
                memberAccountCount.merge(acc.getUserId(), 1L, Long::sum);
            }
            if (Boolean.FALSE.equals(acc.getIncludeInNetWorth())) {
                continue;
            }
            BigDecimal bal = safeAmount(acc.getCurrentBalance());
            totalNetWorth = totalNetWorth.add(bal);
            if (bal.signum() >= 0) {
                totalAssets = totalAssets.add(bal);
            } else {
                totalLiabilities = totalLiabilities.add(bal.abs());
            }
        }

        // 5. 计算本月/上月收支、趋势、分类、来源与成员贡献
        LocalDate monthStart = targetYm.atDay(1);
        LocalDate monthEnd = targetYm.atEndOfMonth();
        YearMonth lastYm = targetYm.minusMonths(1);
        LocalDate lastStart = lastYm.atDay(1);
        LocalDate lastEnd = lastYm.atEndOfMonth();
        LocalDate today = LocalDate.now(DEFAULT_ZONE);

        BigDecimal monthExpense = BigDecimal.ZERO;
        BigDecimal monthIncome = BigDecimal.ZERO;
        BigDecimal lastMonthExpense = BigDecimal.ZERO;
        BigDecimal lastMonthIncome = BigDecimal.ZERO;
        long monthRecordCount = 0;
        long todayRecordCount = 0;

        // 近 6 个月趋势初始化
        Map<String, BigDecimal[]> monthlyBuckets = new LinkedHashMap<>();
        Map<String, Long> monthlyCounts = new LinkedHashMap<>();
        for (int i = 5; i >= 0; i--) {
            String key = targetYm.minusMonths(i).format(YM_FMT);
            monthlyBuckets.put(key, new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO });
            monthlyCounts.put(key, 0L);
        }

        // 当月每日趋势初始化
        Map<String, BigDecimal[]> dailyBuckets = new LinkedHashMap<>();
        Map<String, Long> dailyCounts = new LinkedHashMap<>();
        for (int d = 1; d <= targetYm.lengthOfMonth(); d++) {
            String key = targetYm.atDay(d).format(DATE_FMT);
            dailyBuckets.put(key, new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO });
            dailyCounts.put(key, 0L);
        }

        // 成员维度统计
        Map<Long, BigDecimal> memberMonthExpense = new HashMap<>();
        Map<Long, BigDecimal> memberMonthIncome = new HashMap<>();
        Map<Long, Long> memberMonthCount = new HashMap<>();
        Map<Long, Long> memberTotalCount = new HashMap<>();
        Set<Long> activeMonthUsers = new HashSet<>();

        // 分类 & 来源统计（本月）
        Map<Long, BigDecimal> expenseCatAmount = new HashMap<>();
        Map<Long, Long> expenseCatCount = new HashMap<>();
        Map<Long, BigDecimal> incomeCatAmount = new HashMap<>();
        Map<Long, Long> incomeCatCount = new HashMap<>();
        Map<String, BigDecimal> sourceAmount = new HashMap<>();
        Map<String, Long> sourceCount = new HashMap<>();

        for (LedgerRecordEntity r : allRecords) {
            LocalDate rd = r.getRecordDate();
            if (rd == null && r.getRecordTime() != null) {
                rd = r.getRecordTime().atZoneSameInstant(DEFAULT_ZONE).toLocalDate();
            }
            if (rd == null) {
                continue;
            }
            BigDecimal amt = safeAmount(r.getAmount());
            boolean isExpense = Integer.valueOf(1).equals(r.getDirection());
            boolean isIncome = Integer.valueOf(2).equals(r.getDirection());
            boolean countInTotal = !Boolean.FALSE.equals(r.getIncludeInTotal());
            Long uid = r.getUserId();

            if (uid != null) {
                memberTotalCount.merge(uid, 1L, Long::sum);
            }
            if (rd.equals(today)) {
                todayRecordCount++;
            }

            // 近 6 个月趋势
            String ymKey = YearMonth.from(rd).format(YM_FMT);
            if (monthlyBuckets.containsKey(ymKey) && countInTotal) {
                if (isExpense) {
                    monthlyBuckets.get(ymKey)[0] = monthlyBuckets.get(ymKey)[0].add(amt);
                } else if (isIncome) {
                    monthlyBuckets.get(ymKey)[1] = monthlyBuckets.get(ymKey)[1].add(amt);
                }
                monthlyCounts.merge(ymKey, 1L, Long::sum);
            }

            // 上月对比
            if (!rd.isBefore(lastStart) && !rd.isAfter(lastEnd) && countInTotal) {
                if (isExpense) {
                    lastMonthExpense = lastMonthExpense.add(amt);
                } else if (isIncome) {
                    lastMonthIncome = lastMonthIncome.add(amt);
                }
            }

            // 当月明细聚合
            if (!rd.isBefore(monthStart) && !rd.isAfter(monthEnd)) {
                monthRecordCount++;
                if (uid != null) {
                    activeMonthUsers.add(uid);
                    memberMonthCount.merge(uid, 1L, Long::sum);
                }

                String src = StringUtils.hasText(r.getSourceType()) ? r.getSourceType() : "manual";
                sourceCount.merge(src, 1L, Long::sum);
                sourceAmount.merge(src, amt, BigDecimal::add);

                if (countInTotal) {
                    String dayKey = rd.format(DATE_FMT);
                    if (isExpense) {
                        monthExpense = monthExpense.add(amt);
                        if (uid != null) {
                            memberMonthExpense.merge(uid, amt, BigDecimal::add);
                        }
                        if (dailyBuckets.containsKey(dayKey)) {
                            dailyBuckets.get(dayKey)[0] = dailyBuckets.get(dayKey)[0].add(amt);
                            dailyCounts.merge(dayKey, 1L, Long::sum);
                        }
                        Long cid = r.getCategoryId() != null ? r.getCategoryId() : 0L;
                        expenseCatAmount.merge(cid, amt, BigDecimal::add);
                        expenseCatCount.merge(cid, 1L, Long::sum);
                    } else if (isIncome) {
                        monthIncome = monthIncome.add(amt);
                        if (uid != null) {
                            memberMonthIncome.merge(uid, amt, BigDecimal::add);
                        }
                        if (dailyBuckets.containsKey(dayKey)) {
                            dailyBuckets.get(dayKey)[1] = dailyBuckets.get(dayKey)[1].add(amt);
                            dailyCounts.merge(dayKey, 1L, Long::sum);
                        }
                        Long cid = r.getCategoryId() != null ? r.getCategoryId() : 0L;
                        incomeCatAmount.merge(cid, amt, BigDecimal::add);
                        incomeCatCount.merge(cid, 1L, Long::sum);
                    }
                }
            }
        }

        // 6. 心愿统计
        long wishInProgressCount = 0;
        long wishAchievedCount = 0;
        BigDecimal wishTargetTotal = BigDecimal.ZERO;
        BigDecimal wishSavedTotal = BigDecimal.ZERO;
        Map<Long, Long> memberWishCount = new HashMap<>();
        List<FamilyWishItem> featuredWishes = new ArrayList<>();
        for (LedgerWishEntity w : wishes) {
            if (w.getUserId() != null) {
                memberWishCount.merge(w.getUserId(), 1L, Long::sum);
            }
            Integer st = w.getStatus();
            if (st != null && (st == 1 || st == 2 || st == 3)) {
                wishInProgressCount++;
            } else if (st != null && (st == 4 || st == 5)) {
                wishAchievedCount++;
            }
            BigDecimal target = safeAmount(w.getTargetAmount());
            BigDecimal saved = safeAmount(w.getSavedAmount());
            if (st == null || st != 6) {
                wishTargetTotal = wishTargetTotal.add(target);
                wishSavedTotal = wishSavedTotal.add(saved);
            }
            if (featuredWishes.size() < 6) {
                BigDecimal progress = target.signum() > 0
                    ? saved.multiply(BigDecimal.valueOf(100))
                        .divide(target, 1, RoundingMode.HALF_UP)
                        .min(BigDecimal.valueOf(100))
                    : BigDecimal.ZERO;
                featuredWishes.add(FamilyWishItem.builder()
                    .id(w.getId())
                    .wishName(w.getWishName())
                    .ownerName(userNameMap.getOrDefault(w.getUserId(), "家庭成员"))
                    .coverUrl(w.getCoverUrl())
                    .status(st)
                    .targetAmount(target)
                    .savedAmount(saved)
                    .progress(progress)
                    .isPriority(Boolean.TRUE.equals(w.getIsPriority()))
                    .isPinnedHome(Boolean.TRUE.equals(w.getIsPinnedHome()))
                    .build());
            }
        }

        // 7. 组装成员贡献排行
        List<FamilyMemberStatItem> memberStats = new ArrayList<>();
        for (Map<String, Object> m : memberRows) {
            long uid = ((Number) m.get("user_id")).longValue();
            BigDecimal mExp = memberMonthExpense.getOrDefault(uid, BigDecimal.ZERO);
            BigDecimal mInc = memberMonthIncome.getOrDefault(uid, BigDecimal.ZERO);
            memberStats.add(FamilyMemberStatItem.builder()
                .userId(uid)
                .memberName(userNameMap.getOrDefault(uid, "成员#" + uid))
                .role(Objects.toString(m.get("role"), "viewer"))
                .isGuardian(Boolean.TRUE.equals(m.get("is_guardian")))
                .monthExpense(mExp)
                .expenseRatio(calcRatio(mExp, monthExpense))
                .monthIncome(mInc)
                .incomeRatio(calcRatio(mInc, monthIncome))
                .monthNet(mInc.subtract(mExp))
                .monthRecordCount(memberMonthCount.getOrDefault(uid, 0L))
                .totalRecordCount(memberTotalCount.getOrDefault(uid, 0L))
                .accountCount(memberAccountCount.getOrDefault(uid, 0L))
                .wishCount(memberWishCount.getOrDefault(uid, 0L))
                .build());
        }
        memberStats.sort(Comparator.comparing(FamilyMemberStatItem::getMonthExpense).reversed()
            .thenComparing(FamilyMemberStatItem::getMonthIncome, Comparator.reverseOrder()));

        // 8. 组装趋势、分类、来源、账户、最近流水
        List<MonthlyTrendItem> monthlyTrend = new ArrayList<>();
        for (Map.Entry<String, BigDecimal[]> entry : monthlyBuckets.entrySet()) {
            BigDecimal exp = entry.getValue()[0];
            BigDecimal inc = entry.getValue()[1];
            monthlyTrend.add(MonthlyTrendItem.builder()
                .month(entry.getKey())
                .expense(exp)
                .income(inc)
                .net(inc.subtract(exp))
                .recordCount(monthlyCounts.getOrDefault(entry.getKey(), 0L))
                .build());
        }

        List<DailyTrendItem> dailyTrend = new ArrayList<>();
        for (Map.Entry<String, BigDecimal[]> entry : dailyBuckets.entrySet()) {
            dailyTrend.add(DailyTrendItem.builder()
                .date(entry.getKey())
                .expense(entry.getValue()[0])
                .income(entry.getValue()[1])
                .recordCount(dailyCounts.getOrDefault(entry.getKey(), 0L))
                .build());
        }

        List<CategoryStatItem> expenseCategories = buildCategoryStats(expenseCatAmount, expenseCatCount, monthExpense, categoryMap, 8);
        List<CategoryStatItem> incomeCategories = buildCategoryStats(incomeCatAmount, incomeCatCount, monthIncome, categoryMap, 6);
        List<SourceStatItem> recordSourceStats = buildSourceStats(sourceCount, sourceAmount, monthRecordCount);

        List<FamilyAccountItem> accountItems = new ArrayList<>();
        for (LedgerAccountEntity a : accounts) {
            accountItems.add(FamilyAccountItem.builder()
                .id(a.getId())
                .accountName(a.getAccountName())
                .ownerName(userNameMap.getOrDefault(a.getUserId(), "家庭成员"))
                .institutionName(a.getInstitutionName())
                .subtitle(a.getSubtitle())
                .currentBalance(safeAmount(a.getCurrentBalance()))
                .currencyCode(StringUtils.hasText(a.getCurrencyCode()) ? a.getCurrencyCode() : currencyCode)
                .themeColor(StringUtils.hasText(a.getThemeColor()) ? a.getThemeColor() : "#006a42")
                .isDefault(Boolean.TRUE.equals(a.getIsDefault()))
                .includeInNetWorth(!Boolean.FALSE.equals(a.getIncludeInNetWorth()))
                .build());
        }

        List<RecentRecordItem> recentRecords = new ArrayList<>();
        for (LedgerRecordEntity r : allRecords) {
            if (recentRecords.size() >= 12) {
                break;
            }
            LedgerCategoryEntity cat = r.getCategoryId() != null ? categoryMap.get(r.getCategoryId()) : null;
            LedgerAccountEntity acc = r.getAccountId() != null ? accountMap.get(r.getAccountId()) : null;
            recentRecords.add(RecentRecordItem.builder()
                .id(r.getId())
                .userId(r.getUserId())
                .userName(userNameMap.getOrDefault(r.getUserId(), "家庭成员"))
                .direction(r.getDirection())
                .amount(safeAmount(r.getAmount()))
                .currencyCode(StringUtils.hasText(r.getCurrencyCode()) ? r.getCurrencyCode() : currencyCode)
                .categoryName(cat != null ? cat.getCategoryName() : "未分类")
                .accountName(acc != null ? acc.getAccountName() : "默认账户")
                .recordDate(r.getRecordDate() != null ? r.getRecordDate().format(DATE_FMT) : "")
                .recordTime(r.getRecordTime() != null ? r.getRecordTime().atZoneSameInstant(DEFAULT_ZONE).format(DT_FMT) : "")
                .sourceType(r.getSourceType())
                .remark(r.getRemark())
                .build());
        }

        BigDecimal monthNet = monthIncome.subtract(monthExpense);
        BigDecimal savingRate = monthIncome.signum() > 0
            ? monthNet.multiply(BigDecimal.valueOf(100)).divide(monthIncome, 1, RoundingMode.HALF_UP)
            : BigDecimal.ZERO;
        BigDecimal avgExpensePerMember = !memberRows.isEmpty()
            ? monthExpense.divide(BigDecimal.valueOf(memberRows.size()), 2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO;

        return LedgerFamilyDashboardVO.builder()
            .hasFamilyBook(true)
            .statMonth(statMonth)
            .book(FamilyBookMeta.builder()
                .ledgerId(ledgerId)
                .bookName(bookName)
                .status(bookStatus)
                .currencyCode(currencyCode)
                .ownerName(ownerName)
                .myRole(myRole)
                .memberCount(memberRows.size())
                .activeMemberCount(activeMonthUsers.size())
                .build())
            .availableBooks(availableBooks)
            .kpi(FamilyKpi.builder()
                .memberCount(memberRows.size())
                .activeMemberCount(activeMonthUsers.size())
                .accountCount(accounts.size())
                .totalNetWorth(totalNetWorth)
                .totalAssets(totalAssets)
                .totalLiabilities(totalLiabilities)
                .monthExpense(monthExpense)
                .monthIncome(monthIncome)
                .monthNet(monthNet)
                .lastMonthExpense(lastMonthExpense)
                .lastMonthIncome(lastMonthIncome)
                .savingRate(savingRate)
                .avgExpensePerMember(avgExpensePerMember)
                .monthRecordCount(monthRecordCount)
                .todayRecordCount(todayRecordCount)
                .totalRecordCount(allRecords.size())
                .wishTotalCount(wishes.size())
                .wishInProgressCount(wishInProgressCount)
                .wishAchievedCount(wishAchievedCount)
                .wishTargetTotal(wishTargetTotal)
                .wishSavedTotal(wishSavedTotal)
                .build())
            .monthlyTrend(monthlyTrend)
            .dailyTrend(dailyTrend)
            .memberStats(memberStats)
            .expenseCategories(expenseCategories)
            .incomeCategories(incomeCategories)
            .recordSourceStats(recordSourceStats)
            .accounts(accountItems)
            .featuredWishes(featuredWishes)
            .recentRecords(recentRecords)
            .build();
    }

    private YearMonth parseMonth(String month) {
        if (StringUtils.hasText(month)) {
            try {
                return YearMonth.parse(month.trim(), YM_FMT);
            } catch (Exception ignored) {
                // fallback to current month
            }
        }
        return YearMonth.now(DEFAULT_ZONE);
    }

    private Map<Long, LedgerCategoryEntity> loadCategoryMap(List<LedgerRecordEntity> records) {
        Set<Long> ids = new HashSet<>();
        for (LedgerRecordEntity r : records) {
            if (r.getCategoryId() != null) {
                ids.add(r.getCategoryId());
            }
        }
        Map<Long, LedgerCategoryEntity> map = new HashMap<>();
        if (ids.isEmpty()) {
            return map;
        }
        List<LedgerCategoryEntity> list = categoryMapper.selectListByIds(ids);
        for (LedgerCategoryEntity c : list) {
            if (c != null && c.getId() != null) {
                map.put(c.getId(), c);
            }
        }
        return map;
    }

    private List<CategoryStatItem> buildCategoryStats(
        Map<Long, BigDecimal> amountMap,
        Map<Long, Long> countMap,
        BigDecimal total,
        Map<Long, LedgerCategoryEntity> categoryMap,
        int limit
    ) {
        List<Map.Entry<Long, BigDecimal>> entries = new ArrayList<>(amountMap.entrySet());
        entries.sort(Map.Entry.<Long, BigDecimal>comparingByValue().reversed());
        List<CategoryStatItem> list = new ArrayList<>();
        int idx = 0;
        for (Map.Entry<Long, BigDecimal> e : entries) {
            if (idx >= limit) {
                break;
            }
            LedgerCategoryEntity cat = categoryMap.get(e.getKey());
            String color = (cat != null && StringUtils.hasText(cat.getIconColor()))
                ? cat.getIconColor()
                : CHART_PALETTE.get(idx % CHART_PALETTE.size());
            list.add(CategoryStatItem.builder()
                .categoryId(e.getKey())
                .categoryName(cat != null ? cat.getCategoryName() : "未分类")
                .amount(e.getValue())
                .count(countMap.getOrDefault(e.getKey(), 0L))
                .ratio(calcRatio(e.getValue(), total))
                .color(color)
                .build());
            idx++;
        }
        return list;
    }

    private List<SourceStatItem> buildSourceStats(
        Map<String, Long> countMap,
        Map<String, BigDecimal> amountMap,
        long totalCount
    ) {
        Map<String, String> labels = Map.of(
            "manual", "手动记账",
            "ai_ocr", "AI识图记账",
            "shortcut", "快捷指令",
            "import", "批量导入",
            "recurring", "周期记账"
        );
        List<SourceStatItem> result = new ArrayList<>();
        countMap.entrySet().stream()
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
            .forEach(e -> {
                BigDecimal ratio = totalCount > 0
                    ? BigDecimal.valueOf(e.getValue() * 100.0 / totalCount).setScale(1, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
                result.add(SourceStatItem.builder()
                    .sourceType(e.getKey())
                    .label(labels.getOrDefault(e.getKey(), e.getKey()))
                    .count(e.getValue())
                    .amount(amountMap.getOrDefault(e.getKey(), BigDecimal.ZERO))
                    .ratio(ratio)
                    .build());
            });
        return result;
    }

    private String resolveUserName(long userId, Map<Long, String> cache) {
        if (cache.containsKey(userId)) {
            return cache.get(userId);
        }
        BaseSysUserEntity u = sysUserMapper.selectOneById(userId);
        if (u == null) {
            return "用户#" + userId;
        }
        String name = StringUtils.hasText(u.getNickName()) ? u.getNickName()
            : (StringUtils.hasText(u.getName()) ? u.getName() : u.getUsername());
        return StringUtils.hasText(name) ? name : "用户#" + userId;
    }

    private BigDecimal safeAmount(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal calcRatio(BigDecimal part, BigDecimal total) {
        if (total == null || total.signum() <= 0 || part == null || part.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        return part.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP);
    }
}
