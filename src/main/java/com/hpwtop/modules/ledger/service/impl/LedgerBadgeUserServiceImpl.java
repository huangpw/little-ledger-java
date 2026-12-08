package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.mapper.LedgerBadgeMapper;
import com.hpwtop.modules.ledger.mapper.LedgerBadgeUserMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerBadgeEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerBadgeUserEntity;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeEvaluateForm;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeUserForm;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeUserQueryForm;
import com.hpwtop.modules.ledger.service.LedgerBadgeUserService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.UpdateEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class LedgerBadgeUserServiceImpl implements LedgerBadgeUserService {
    private static final long DEFAULT_LEDGER_ID = 0L;
    private static final Set<String> GRANT_SOURCES = Set.of("auto", "manual");

    private final LedgerBadgeUserMapper mapper;
    private final LedgerBadgeMapper badgeMapper;
    private final DataScopeHelper dataScopeHelper;
    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public Long add(Long operatorId, LedgerBadgeUserForm form) {
        requireUser(operatorId);
        if (form == null || form.getBadgeId() == null || form.getBadgeId() <= 0) {
            throw new HpwtopException("徽章 ID 无效", 400);
        }
        LedgerBadgeEntity badge = ensureBadgeExists(form.getBadgeId());
        long ledgerId = resolveLedgerId(form.getLedgerId());

        boolean admin = isAdminUser();
        long targetUserId = (admin && form.getUserId() != null && form.getUserId() > 0)
            ? form.getUserId()
            : operatorId;
        dataScopeHelper.assertCanAccessUser(operatorId, targetUserId);

        long duplicate = mapper.selectCountByQuery(activeRecords()
            .eq(LedgerBadgeUserEntity::getUserId, targetUserId)
            .eq(LedgerBadgeUserEntity::getLedgerId, ledgerId)
            .eq(LedgerBadgeUserEntity::getBadgeId, badge.getId()));
        if (duplicate > 0) {
            throw new HpwtopException("该用户在此账本下已存在该徽章记录", 409);
        }

        BigDecimal targetVal = (form.getTargetValue() != null && form.getTargetValue().compareTo(BigDecimal.ZERO) > 0)
            ? form.getTargetValue()
            : (badge.getTargetValue() != null ? badge.getTargetValue() : BigDecimal.ONE);
        BigDecimal currentVal = form.getCurrentValue() != null ? form.getCurrentValue() : BigDecimal.ZERO;
        if (currentVal.compareTo(BigDecimal.ZERO) < 0) {
            throw new HpwtopException("当前进度值不能为负数", 400);
        }

        int progress = calcProgress(currentVal, targetVal);
        boolean unlocked = form.getIsUnlocked() != null ? form.getIsUnlocked() : progress >= 100;
        if (unlocked && progress < 100) {
            progress = 100;
        }
        OffsetDateTime unlockedAt = unlocked
            ? (form.getUnlockedAt() != null ? form.getUnlockedAt() : OffsetDateTime.now())
            : null;
        boolean worn = unlocked && Boolean.TRUE.equals(form.getIsWorn());
        String grantSource = validateGrantSource(form.getGrantSource(), "manual");

        if (worn) {
            clearWornFlags(targetUserId, ledgerId, null);
        }

        LedgerBadgeUserEntity entity = new LedgerBadgeUserEntity();
        entity.setLedgerId(ledgerId);
        entity.setUserId(targetUserId);
        entity.setBadgeId(badge.getId());
        entity.setCurrentValue(currentVal);
        entity.setTargetValue(targetVal);
        entity.setProgressPercent(progress);
        entity.setIsUnlocked(unlocked);
        entity.setUnlockedAt(unlockedAt);
        entity.setIsWorn(worn);
        entity.setGrantSource(grantSource);
        entity.setRemark(form.getRemark() != null ? form.getRemark().strip() : "");
        entity.setIsDeleted(false);
        mapper.insertSelective(entity);
        return entity.getId();
    }

    @Override
    @Transactional
    public void update(Long operatorId, LedgerBadgeUserForm form) {
        requireUser(operatorId);
        if (form == null || form.getId() == null || form.getId() <= 0) {
            throw new HpwtopException("记录 ID 无效", 400);
        }

        LedgerBadgeUserEntity current = findRecordForAccess(form.getId(), operatorId);
        long nextLedgerId = form.getLedgerId() != null ? resolveLedgerId(form.getLedgerId()) : current.getLedgerId();
        Long nextBadgeId = form.getBadgeId() != null ? form.getBadgeId() : current.getBadgeId();
        LedgerBadgeEntity badge = ensureBadgeExists(nextBadgeId);

        boolean admin = isAdminUser();
        long nextUserId = (admin && form.getUserId() != null && form.getUserId() > 0)
            ? form.getUserId()
            : current.getUserId();
        dataScopeHelper.assertCanAccessUser(operatorId, nextUserId);

        if (nextUserId != current.getUserId()
            || nextLedgerId != current.getLedgerId()
            || !nextBadgeId.equals(current.getBadgeId())) {
            long duplicate = mapper.selectCountByQuery(activeRecords()
                .eq(LedgerBadgeUserEntity::getUserId, nextUserId)
                .eq(LedgerBadgeUserEntity::getLedgerId, nextLedgerId)
                .eq(LedgerBadgeUserEntity::getBadgeId, nextBadgeId)
                .ne(LedgerBadgeUserEntity::getId, current.getId()));
            if (duplicate > 0) {
                throw new HpwtopException("目标用户与徽章的记录已存在", 409);
            }
        }

        BigDecimal nextTarget = (form.getTargetValue() != null && form.getTargetValue().compareTo(BigDecimal.ZERO) > 0)
            ? form.getTargetValue()
            : (current.getTargetValue() != null ? current.getTargetValue() : badge.getTargetValue());
        BigDecimal nextCurrent = form.getCurrentValue() != null ? form.getCurrentValue() : current.getCurrentValue();
        if (nextCurrent.compareTo(BigDecimal.ZERO) < 0) {
            throw new HpwtopException("当前进度值不能为负数", 400);
        }

        int nextProgress = calcProgress(nextCurrent, nextTarget);
        boolean nextUnlocked = form.getIsUnlocked() != null
            ? form.getIsUnlocked()
            : Boolean.TRUE.equals(current.getIsUnlocked()) || nextProgress >= 100;
        if (nextUnlocked && nextProgress < 100) {
            nextProgress = 100;
        }
        OffsetDateTime nextUnlockedAt = nextUnlocked
            ? (form.getUnlockedAt() != null
                ? form.getUnlockedAt()
                : (current.getUnlockedAt() != null ? current.getUnlockedAt() : OffsetDateTime.now()))
            : null;
        boolean nextWorn = nextUnlocked && (form.getIsWorn() != null
            ? form.getIsWorn()
            : Boolean.TRUE.equals(current.getIsWorn()));
        String nextGrantSource = form.getGrantSource() != null
            ? validateGrantSource(form.getGrantSource(), current.getGrantSource())
            : current.getGrantSource();

        if (nextWorn) {
            clearWornFlags(nextUserId, nextLedgerId, current.getId());
        }

        LedgerBadgeUserEntity changes = new LedgerBadgeUserEntity();
        changes.setLedgerId(nextLedgerId);
        changes.setUserId(nextUserId);
        changes.setBadgeId(nextBadgeId);
        changes.setCurrentValue(nextCurrent);
        changes.setTargetValue(nextTarget);
        changes.setProgressPercent(nextProgress);
        changes.setIsUnlocked(nextUnlocked);
        changes.setUnlockedAt(nextUnlockedAt);
        changes.setIsWorn(nextWorn);
        changes.setGrantSource(nextGrantSource);
        if (form.getRemark() != null) {
            changes.setRemark(form.getRemark().strip());
        }

        LedgerBadgeUserEntity patch = UpdateEntity.ofNotNull(changes);
        if (!nextUnlocked) {
            patch.setUnlockedAt(null);
            patch.setIsWorn(false);
        }
        mapper.updateByQuery(patch, true, activeRecords().eq(LedgerBadgeUserEntity::getId, current.getId()));
    }

    @Override
    @Transactional
    public void delete(Long operatorId, List<Long> ids) {
        requireUser(operatorId);
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new HpwtopException("ids 必须包含有效的记录 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        QueryWrapper targetQuery = scopedRecords(operatorId).in(LedgerBadgeUserEntity::getId, targetIds);
        List<LedgerBadgeUserEntity> targets = mapper.selectListByQuery(targetQuery);
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分用户徽章记录不存在", 404);
        }

        LedgerBadgeUserEntity changes = new LedgerBadgeUserEntity();
        changes.setIsDeleted(true);
        changes.setIsWorn(false);
        mapper.updateByQuery(changes, true, targetQuery);
    }

    @Override
    public LedgerBadgeUserEntity info(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("记录 ID 无效", 400);
        }
        LedgerBadgeUserEntity entity = findRecordForAccess(id, operatorId);
        populateDetails(List.of(entity));
        return entity;
    }

    @Override
    public List<LedgerBadgeUserEntity> list(Long operatorId, LedgerBadgeUserQueryForm form) {
        List<LedgerBadgeUserEntity> records = mapper.selectListByQuery(listQuery(operatorId, form));
        populateDetails(records);
        return records;
    }

    @Override
    public PageResult<LedgerBadgeUserEntity> page(Long operatorId, LedgerBadgeUserQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        Page<LedgerBadgeUserEntity> result = mapper.paginate(page, size, listQuery(operatorId, form));
        populateDetails(result.getRecords());
        return PageResult.of(result);
    }

    @Override
    @Transactional
    public void wear(Long operatorId, Long id, Boolean worn) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("记录 ID 无效", 400);
        }
        LedgerBadgeUserEntity current = findRecordForAccess(id, operatorId);
        boolean nextWorn = worn == null || worn;
        if (nextWorn && !Boolean.TRUE.equals(current.getIsUnlocked())) {
            throw new HpwtopException("未点亮的徽章不可佩戴", 400);
        }
        if (nextWorn) {
            clearWornFlags(current.getUserId(), current.getLedgerId(), current.getId());
        }
        LedgerBadgeUserEntity changes = new LedgerBadgeUserEntity();
        changes.setIsWorn(nextWorn);
        mapper.updateByQuery(changes, true, activeRecords().eq(LedgerBadgeUserEntity::getId, current.getId()));
    }

    @Override
    @Transactional
    public Map<String, Object> evaluate(Long operatorId, LedgerBadgeEvaluateForm form) {
        requireUser(operatorId);
        boolean admin = isAdminUser();
        long targetUserId = (admin && form != null && form.getUserId() != null && form.getUserId() > 0)
            ? form.getUserId()
            : operatorId;
        dataScopeHelper.assertCanAccessUser(operatorId, targetUserId);
        long ledgerId = form != null ? resolveLedgerId(form.getLedgerId()) : DEFAULT_LEDGER_ID;

        List<LedgerBadgeEntity> badges = badgeMapper.selectListByQuery(QueryWrapper.create()
            .eq(LedgerBadgeEntity::getIsDeleted, false)
            .eq(LedgerBadgeEntity::getStatus, 1)
            .orderBy(LedgerBadgeEntity::getSortOrder, true)
            .orderBy(LedgerBadgeEntity::getId, true));

        List<LedgerBadgeUserEntity> existingList = mapper.selectListByQuery(activeRecords()
            .eq(LedgerBadgeUserEntity::getUserId, targetUserId)
            .eq(LedgerBadgeUserEntity::getLedgerId, ledgerId));
        Map<Long, LedgerBadgeUserEntity> existingByBadge = new HashMap<>();
        for (LedgerBadgeUserEntity row : existingList) {
            existingByBadge.put(row.getBadgeId(), row);
        }

        Map<String, BigDecimal> metricCache = new HashMap<>();
        int unlockedCount = 0;
        int newlyUnlockedCount = 0;
        List<String> newlyUnlockedNames = new ArrayList<>();
        OffsetDateTime now = OffsetDateTime.now();

        for (LedgerBadgeEntity badge : badges) {
            BigDecimal currentVal = metricCache.computeIfAbsent(
                badge.getRuleCode(),
                code -> computeMetricValue(code, targetUserId, ledgerId));
            BigDecimal targetVal = badge.getTargetValue() != null && badge.getTargetValue().compareTo(BigDecimal.ZERO) > 0
                ? badge.getTargetValue()
                : BigDecimal.ONE;
            int progress = calcProgress(currentVal, targetVal);
            boolean reached = currentVal.compareTo(targetVal) >= 0;

            LedgerBadgeUserEntity existing = existingByBadge.get(badge.getId());
            if (existing == null) {
                LedgerBadgeUserEntity entity = new LedgerBadgeUserEntity();
                entity.setLedgerId(ledgerId);
                entity.setUserId(targetUserId);
                entity.setBadgeId(badge.getId());
                entity.setCurrentValue(currentVal);
                entity.setTargetValue(targetVal);
                entity.setProgressPercent(progress);
                entity.setIsUnlocked(reached);
                entity.setUnlockedAt(reached ? now : null);
                entity.setIsWorn(false);
                entity.setGrantSource("auto");
                entity.setRemark("");
                entity.setIsDeleted(false);
                mapper.insertSelective(entity);
                if (reached) {
                    unlockedCount++;
                    newlyUnlockedCount++;
                    newlyUnlockedNames.add(badge.getBadgeName());
                }
            } else {
                boolean wasUnlocked = Boolean.TRUE.equals(existing.getIsUnlocked());
                boolean finalUnlocked = wasUnlocked || reached;
                int finalProgress = finalUnlocked ? 100 : progress;

                LedgerBadgeUserEntity changes = new LedgerBadgeUserEntity();
                changes.setCurrentValue(currentVal);
                changes.setTargetValue(targetVal);
                changes.setProgressPercent(finalProgress);
                changes.setIsUnlocked(finalUnlocked);
                if (!wasUnlocked && finalUnlocked) {
                    changes.setUnlockedAt(now);
                    newlyUnlockedCount++;
                    newlyUnlockedNames.add(badge.getBadgeName());
                }
                mapper.updateByQuery(changes, true, activeRecords().eq(LedgerBadgeUserEntity::getId, existing.getId()));
                if (finalUnlocked) {
                    unlockedCount++;
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("userId", targetUserId);
        result.put("ledgerId", ledgerId);
        result.put("evaluatedCount", badges.size());
        result.put("unlockedCount", unlockedCount);
        result.put("newlyUnlockedCount", newlyUnlockedCount);
        result.put("newlyUnlockedNames", newlyUnlockedNames);
        return result;
    }

    /**
     * 实时聚合计算全平台各维度业务指标值。
     */
    private BigDecimal computeMetricValue(String ruleCode, long userId, long ledgerId) {
        if (!StringUtils.hasText(ruleCode)) {
            return BigDecimal.ZERO;
        }
        try {
            return switch (ruleCode.trim().toUpperCase()) {
                case "RECORD_COUNT" -> queryCountWithLedger(
                    "SELECT COUNT(*) FROM public.ledger_record WHERE is_deleted = FALSE AND user_id = ?",
                    userId, ledgerId);
                case "DISTINCT_CATEGORY" -> queryCountWithLedger(
                    "SELECT COUNT(DISTINCT category_id) FROM public.ledger_record WHERE is_deleted = FALSE AND user_id = ?",
                    userId, ledgerId);
                case "STREAK_DAYS" -> BigDecimal.valueOf(computeMaxStreakDays(userId, ledgerId));
                case "ACTIVE_ACCOUNT_COUNT" -> queryCountWithLedger(
                    "SELECT COUNT(*) FROM public.ledger_account WHERE is_deleted = FALSE AND status = 1 AND user_id = ?",
                    userId, ledgerId);
                case "TRANSFER_COUNT" -> queryCountWithLedger(
                    "SELECT COUNT(*) FROM public.ledger_transfer WHERE is_deleted = FALSE AND user_id = ?",
                    userId, ledgerId);
                case "DISTINCT_ACCOUNT_TYPE" -> queryCountWithLedger(
                    "SELECT COUNT(DISTINCT account_type_id) FROM public.ledger_account WHERE is_deleted = FALSE AND status = 1 AND user_id = ?",
                    userId, ledgerId);
                case "NET_WORTH_AMOUNT" -> queryDecimalWithLedger(
                    "SELECT COALESCE(SUM(current_balance), 0) FROM public.ledger_account WHERE is_deleted = FALSE AND status = 1 AND include_in_net_worth = TRUE AND user_id = ?",
                    userId, ledgerId).max(BigDecimal.ZERO);
                case "WISH_DEPOSIT_COUNT" -> queryCountWithLedger(
                    "SELECT COUNT(*) FROM public.ledger_wish_vault WHERE is_deleted = FALSE AND direction = 1 AND user_id = ?",
                    userId, ledgerId);
                case "WISH_ACHIEVED_COUNT" -> queryCountWithLedger(
                    "SELECT COUNT(*) FROM public.ledger_wish WHERE is_deleted = FALSE AND status = 5 AND user_id = ?",
                    userId, ledgerId);
                case "FAMILY_MEMBER_COUNT" -> computeMaxFamilyMembers(userId);
                case "FAMILY_RECORD_COUNT" -> computeFamilyRecordCount(userId);
                case "FAMILY_ACTIVE_MONTHS" -> BigDecimal.valueOf(computeFamilyActiveMonths(userId));
                case "AI_RECORD_ADOPT_COUNT" -> queryCountWithLedger(
                    "SELECT COUNT(*) FROM public.ledger_record_ai_log WHERE is_deleted = FALSE AND is_adopted = TRUE AND user_id = ?",
                    userId, ledgerId);
                case "AI_WISH_ADOPT_COUNT" -> queryCountWithLedger(
                    "SELECT COUNT(*) FROM public.ledger_wish_ai_record WHERE is_deleted = FALSE AND is_adopted = TRUE AND user_id = ?",
                    userId, ledgerId);
                case "MONTHLY_SAVING_RATE" -> computeBestMonthlySavingRate(userId, ledgerId);
                case "POSITIVE_NET_MONTHS" -> BigDecimal.valueOf(computeMaxPositiveNetMonths(userId, ledgerId));
                case "BUDGET_PASS_MONTHS" -> BigDecimal.valueOf(computeBudgetPassMonths(userId, ledgerId));
                default -> BigDecimal.ZERO;
            };
        } catch (Exception ex) {
            return BigDecimal.ZERO;
        }
    }

    private BigDecimal queryCountWithLedger(String baseSql, long userId, long ledgerId) {
        Long count = ledgerId > 0
            ? jdbcTemplate.queryForObject(baseSql + " AND ledger_id = ?", Long.class, userId, ledgerId)
            : jdbcTemplate.queryForObject(baseSql, Long.class, userId);
        return BigDecimal.valueOf(count == null ? 0L : count);
    }

    private BigDecimal queryDecimalWithLedger(String baseSql, long userId, long ledgerId) {
        BigDecimal value = ledgerId > 0
            ? jdbcTemplate.queryForObject(baseSql + " AND ledger_id = ?", BigDecimal.class, userId, ledgerId)
            : jdbcTemplate.queryForObject(baseSql, BigDecimal.class, userId);
        return value == null ? BigDecimal.ZERO : value;
    }

    private int computeMaxStreakDays(long userId, long ledgerId) {
        String sql = "SELECT DISTINCT record_date FROM public.ledger_record "
            + "WHERE is_deleted = FALSE AND user_id = ? AND record_date <= CURRENT_DATE"
            + (ledgerId > 0 ? " AND ledger_id = ?" : "")
            + " ORDER BY record_date ASC";
        List<Date> dates = ledgerId > 0
            ? jdbcTemplate.queryForList(sql, Date.class, userId, ledgerId)
            : jdbcTemplate.queryForList(sql, Date.class, userId);
        int maxStreak = 0;
        int currentStreak = 0;
        LocalDate prev = null;
        for (Date d : dates) {
            if (d == null) continue;
            LocalDate cur = d.toLocalDate();
            if (prev != null && prev.plusDays(1).equals(cur)) {
                currentStreak++;
            } else {
                currentStreak = 1;
            }
            if (currentStreak > maxStreak) {
                maxStreak = currentStreak;
            }
            prev = cur;
        }
        return maxStreak;
    }

    private BigDecimal computeMaxFamilyMembers(long userId) {
        Long maxMembers = jdbcTemplate.queryForObject(
            "SELECT COALESCE(MAX(cnt), 0) FROM ("
                + "SELECT m2.ledger_id, COUNT(*) AS cnt "
                + "FROM public.ledger_family_member m1 "
                + "JOIN public.ledger_family_member m2 ON m1.ledger_id = m2.ledger_id "
                + "JOIN public.ledger_book b ON b.id = m1.ledger_id AND b.is_deleted = FALSE AND b.book_type = 'family' "
                + "WHERE m1.user_id = ? AND m1.is_deleted = FALSE AND m1.status = 'active' "
                + "AND m2.is_deleted = FALSE AND m2.status = 'active' "
                + "GROUP BY m2.ledger_id) t",
            Long.class, userId);
        return BigDecimal.valueOf(maxMembers == null ? 0L : maxMembers);
    }

    private BigDecimal computeFamilyRecordCount(long userId) {
        Long maxRecords = jdbcTemplate.queryForObject(
            "SELECT COALESCE(MAX(cnt), 0) FROM ("
                + "SELECT r.ledger_id, COUNT(*) AS cnt "
                + "FROM public.ledger_record r "
                + "JOIN public.ledger_family_member m ON m.ledger_id = r.ledger_id "
                + "JOIN public.ledger_book b ON b.id = r.ledger_id AND b.is_deleted = FALSE AND b.book_type = 'family' "
                + "WHERE m.user_id = ? AND m.is_deleted = FALSE AND m.status = 'active' AND r.is_deleted = FALSE "
                + "GROUP BY r.ledger_id) t",
            Long.class, userId);
        return BigDecimal.valueOf(maxRecords == null ? 0L : maxRecords);
    }

    private int computeFamilyActiveMonths(long userId) {
        List<String> months = jdbcTemplate.queryForList(
            "SELECT DISTINCT TO_CHAR(r.record_date, 'YYYY-MM') AS ym "
                + "FROM public.ledger_record r "
                + "JOIN public.ledger_book b ON b.id = r.ledger_id AND b.is_deleted = FALSE AND b.book_type = 'family' "
                + "WHERE r.is_deleted = FALSE AND r.user_id = ? "
                + "ORDER BY ym ASC",
            String.class, userId);
        return maxConsecutiveMonths(months);
    }

    private BigDecimal computeBestMonthlySavingRate(long userId, long ledgerId) {
        String sql = "SELECT "
            + "SUM(CASE WHEN direction = 2 THEN amount ELSE 0 END) AS income, "
            + "SUM(CASE WHEN direction = 1 THEN amount ELSE 0 END) AS expense "
            + "FROM public.ledger_record "
            + "WHERE is_deleted = FALSE AND include_in_total = TRUE AND user_id = ?"
            + (ledgerId > 0 ? " AND ledger_id = ?" : "")
            + " GROUP BY TO_CHAR(record_date, 'YYYY-MM')";
        List<Map<String, Object>> rows = ledgerId > 0
            ? jdbcTemplate.queryForList(sql, userId, ledgerId)
            : jdbcTemplate.queryForList(sql, userId);
        BigDecimal best = BigDecimal.ZERO;
        for (Map<String, Object> row : rows) {
            BigDecimal income = toDecimal(row.get("income"));
            BigDecimal expense = toDecimal(row.get("expense"));
            if (income.compareTo(BigDecimal.ZERO) > 0 && income.compareTo(expense) > 0) {
                BigDecimal rate = income.subtract(expense)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(income, 2, RoundingMode.HALF_UP);
                if (rate.compareTo(best) > 0) {
                    best = rate;
                }
            }
        }
        return best;
    }

    private int computeMaxPositiveNetMonths(long userId, long ledgerId) {
        String sql = "SELECT TO_CHAR(record_date, 'YYYY-MM') AS ym "
            + "FROM public.ledger_record "
            + "WHERE is_deleted = FALSE AND include_in_total = TRUE AND user_id = ?"
            + (ledgerId > 0 ? " AND ledger_id = ?" : "")
            + " GROUP BY TO_CHAR(record_date, 'YYYY-MM') "
            + "HAVING SUM(CASE WHEN direction = 2 THEN amount ELSE 0 END) > SUM(CASE WHEN direction = 1 THEN amount ELSE 0 END) "
            + "ORDER BY ym ASC";
        List<String> months = ledgerId > 0
            ? jdbcTemplate.queryForList(sql, String.class, userId, ledgerId)
            : jdbcTemplate.queryForList(sql, String.class, userId);
        return maxConsecutiveMonths(months);
    }

    private int computeBudgetPassMonths(long userId, long ledgerId) {
        BigDecimal totalMonthlyBudget = queryDecimalWithLedger(
            "SELECT COALESCE(SUM(monthly_budget), 0) FROM public.ledger_category "
                + "WHERE is_deleted = FALSE AND direction = 1 AND monthly_budget IS NOT NULL AND monthly_budget > 0 AND user_id = ?",
            userId, ledgerId);
        if (totalMonthlyBudget.compareTo(BigDecimal.ZERO) <= 0) {
            return 0;
        }
        String sql = "SELECT TO_CHAR(record_date, 'YYYY-MM') AS ym "
            + "FROM public.ledger_record "
            + "WHERE is_deleted = FALSE AND include_in_total = TRUE AND direction = 1 AND user_id = ?"
            + (ledgerId > 0 ? " AND ledger_id = ?" : "")
            + " GROUP BY TO_CHAR(record_date, 'YYYY-MM') "
            + "HAVING SUM(amount) <= ? "
            + "ORDER BY ym ASC";
        List<String> months = ledgerId > 0
            ? jdbcTemplate.queryForList(sql, String.class, userId, ledgerId, totalMonthlyBudget)
            : jdbcTemplate.queryForList(sql, String.class, userId, totalMonthlyBudget);
        return maxConsecutiveMonths(months);
    }

    private int maxConsecutiveMonths(List<String> months) {
        int maxRun = 0;
        int curRun = 0;
        YearMonth prev = null;
        for (String ymText : months) {
            if (!StringUtils.hasText(ymText)) continue;
            try {
                YearMonth cur = YearMonth.parse(ymText.trim());
                if (prev != null && prev.plusMonths(1).equals(cur)) {
                    curRun++;
                } else {
                    curRun = 1;
                }
                if (curRun > maxRun) {
                    maxRun = curRun;
                }
                prev = cur;
            } catch (Exception ignored) {
                // ignore malformed month
            }
        }
        return maxRun;
    }

    private BigDecimal toDecimal(Object val) {
        if (val instanceof BigDecimal bd) return bd;
        if (val instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
        return BigDecimal.ZERO;
    }

    private int calcProgress(BigDecimal current, BigDecimal target) {
        if (target == null || target.compareTo(BigDecimal.ZERO) <= 0) {
            return 100;
        }
        if (current == null || current.compareTo(BigDecimal.ZERO) <= 0) {
            return 0;
        }
        if (current.compareTo(target) >= 0) {
            return 100;
        }
        return current.multiply(BigDecimal.valueOf(100))
            .divide(target, 0, RoundingMode.DOWN)
            .intValue();
    }

    private void clearWornFlags(long userId, long ledgerId, Long excludeId) {
        QueryWrapper query = activeRecords()
            .eq(LedgerBadgeUserEntity::getUserId, userId)
            .eq(LedgerBadgeUserEntity::getLedgerId, ledgerId)
            .eq(LedgerBadgeUserEntity::getIsWorn, true);
        if (excludeId != null) {
            query.ne(LedgerBadgeUserEntity::getId, excludeId);
        }
        LedgerBadgeUserEntity reset = new LedgerBadgeUserEntity();
        reset.setIsWorn(false);
        mapper.updateByQuery(reset, true, query);
    }

    private void populateDetails(List<LedgerBadgeUserEntity> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        Set<Long> badgeIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        Set<Long> ledgerIds = new HashSet<>();
        for (LedgerBadgeUserEntity item : records) {
            if (item.getBadgeId() != null) badgeIds.add(item.getBadgeId());
            if (item.getUserId() != null) userIds.add(item.getUserId());
            if (item.getLedgerId() != null && item.getLedgerId() > 0) ledgerIds.add(item.getLedgerId());
        }

        Map<Long, LedgerBadgeEntity> badgeMap = new HashMap<>();
        if (!badgeIds.isEmpty()) {
            for (LedgerBadgeEntity b : badgeMapper.selectListByIds(badgeIds)) {
                badgeMap.put(b.getId(), b);
            }
        }

        Map<Long, String> userNameMap = resolveUserNames(userIds);
        Map<Long, String> ledgerShortNameMap = LedgerBookLookup.resolveShortNames(jdbcTemplate, ledgerIds);

        for (LedgerBadgeUserEntity item : records) {
            LedgerBadgeEntity badge = badgeMap.get(item.getBadgeId());
            if (badge != null) {
                item.setBadgeCode(badge.getBadgeCode());
                item.setBadgeName(badge.getBadgeName());
                item.setBadgeCategory(badge.getCategory());
                item.setBadgeTier(badge.getTier());
                item.setBadgeUnit(badge.getUnit());
                item.setBadgeDescription(badge.getDescription());
                item.setBadgeIcon(badge.getIcon());
                item.setBadgeIconColor(badge.getIconColor());
                item.setBadgeIconBgColor(badge.getIconBgColor());
            }
            if (item.getUserId() != null) {
                item.setUserName(userNameMap.getOrDefault(item.getUserId(), "用户#" + item.getUserId()));
            }
            if (item.getLedgerId() != null && item.getLedgerId() > 0) {
                item.setLedgerShortName(ledgerShortNameMap.getOrDefault(item.getLedgerId(), "账本#" + item.getLedgerId()));
            } else {
                item.setLedgerShortName("个人总成就");
            }
        }
    }

    private Map<Long, String> resolveUserNames(Set<Long> userIds) {
        Map<Long, String> result = new HashMap<>();
        if (userIds.isEmpty()) {
            return result;
        }
        String placeholders = String.join(",", userIds.stream().map(id -> "?").toList());
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
            "SELECT id, COALESCE(NULLIF(nick_name, ''), NULLIF(name, ''), username) AS display_name "
                + "FROM base_sys_user WHERE id IN (" + placeholders + ")",
            userIds.toArray());
        for (Map<String, Object> row : rows) {
            Object idObj = row.get("id");
            Object nameObj = row.get("display_name");
            if (idObj instanceof Number n && nameObj != null) {
                result.put(n.longValue(), String.valueOf(nameObj));
            }
        }
        return result;
    }

    private LedgerBadgeEntity ensureBadgeExists(Long badgeId) {
        LedgerBadgeEntity badge = badgeMapper.selectOneByQuery(QueryWrapper.create()
            .eq(LedgerBadgeEntity::getId, badgeId)
            .eq(LedgerBadgeEntity::getIsDeleted, false));
        if (badge == null) {
            throw new HpwtopException("关联徽章不存在", 404);
        }
        return badge;
    }

    private LedgerBadgeUserEntity findRecordForAccess(Long id, Long operatorId) {
        LedgerBadgeUserEntity entity = mapper.selectOneByQuery(scopedRecords(operatorId)
            .eq(LedgerBadgeUserEntity::getId, id));
        if (entity == null) {
            throw new HpwtopException("用户徽章记录不存在", 404);
        }
        return entity;
    }

    private boolean isAdminUser() {
        return HpwtopSecurityUtil.getCurrentUserType() == UserTypeEnum.ADMIN;
    }

    private void requireUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new HpwtopException("未登录", 401);
        }
    }

    private long resolveLedgerId(Long ledgerId) {
        if (ledgerId == null) {
            return DEFAULT_LEDGER_ID;
        }
        if (ledgerId < DEFAULT_LEDGER_ID) {
            throw new HpwtopException("所属账本 ID 不能为负数", 400);
        }
        return ledgerId;
    }

    private String validateGrantSource(String value, String defaultVal) {
        if (!StringUtils.hasText(value)) {
            return StringUtils.hasText(defaultVal) ? defaultVal : "auto";
        }
        String trimmed = value.strip();
        if (!GRANT_SOURCES.contains(trimmed)) {
            throw new HpwtopException("发放方式必须为 auto 或 manual", 400);
        }
        return trimmed;
    }

    private QueryWrapper activeRecords() {
        return QueryWrapper.create().eq(LedgerBadgeUserEntity::getIsDeleted, false);
    }

    private QueryWrapper scopedRecords(Long userId) {
        requireUser(userId);
        QueryWrapper query = activeRecords();
        dataScopeHelper.applyUserScope(query, userId, LedgerBadgeUserEntity::getUserId, LedgerBadgeUserEntity::getId);
        return query;
    }

    private QueryWrapper listQuery(Long operatorId, LedgerBadgeUserQueryForm form) {
        requireUser(operatorId);
        boolean admin = isAdminUser();
        QueryWrapper query = scopedRecords(operatorId);

        if (form != null) {
            if (form.getLedgerId() != null) {
                query.eq(LedgerBadgeUserEntity::getLedgerId, resolveLedgerId(form.getLedgerId()));
            }
            if (admin && form.getUserId() != null) {
                if (form.getUserId() <= 0) {
                    throw new HpwtopException("用户 ID 无效", 400);
                }
                query.eq(LedgerBadgeUserEntity::getUserId, form.getUserId());
            }
            query.eq(LedgerBadgeUserEntity::getBadgeId, form.getBadgeId(), form.getBadgeId() != null)
                .eq(LedgerBadgeUserEntity::getIsUnlocked, form.getIsUnlocked(), form.getIsUnlocked() != null)
                .eq(LedgerBadgeUserEntity::getIsWorn, form.getIsWorn(), form.getIsWorn() != null);

            if (StringUtils.hasText(form.getGrantSource())) {
                query.eq(LedgerBadgeUserEntity::getGrantSource, validateGrantSource(form.getGrantSource(), "auto"));
            }

            if (StringUtils.hasText(form.getBadgeCategory())) {
                List<LedgerBadgeEntity> catBadges = badgeMapper.selectListByQuery(QueryWrapper.create()
                    .eq(LedgerBadgeEntity::getIsDeleted, false)
                    .eq(LedgerBadgeEntity::getCategory, form.getBadgeCategory().strip()));
                Set<Long> catBadgeIds = new HashSet<>();
                for (LedgerBadgeEntity b : catBadges) {
                    if (b.getId() != null) catBadgeIds.add(b.getId());
                }
                if (catBadgeIds.isEmpty()) {
                    query.eq(LedgerBadgeUserEntity::getId, -1L);
                } else {
                    query.in(LedgerBadgeUserEntity::getBadgeId, catBadgeIds);
                }
            }

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                Long numericKw = parsePositiveLong(kw);
                List<LedgerBadgeEntity> matchedBadges = badgeMapper.selectListByQuery(QueryWrapper.create()
                    .eq(LedgerBadgeEntity::getIsDeleted, false)
                    .and(w -> {
                        w.like(LedgerBadgeEntity::getBadgeName, kw)
                            .or(LedgerBadgeEntity::getBadgeCode).like(kw);
                    }));
                Set<Long> matchedBadgeIds = new HashSet<>();
                for (LedgerBadgeEntity b : matchedBadges) {
                    if (b.getId() != null) matchedBadgeIds.add(b.getId());
                }

                if (numericKw != null && !matchedBadgeIds.isEmpty()) {
                    query.and(w -> {
                        w.eq(LedgerBadgeUserEntity::getUserId, numericKw)
                            .or(LedgerBadgeUserEntity::getBadgeId).eq(numericKw)
                            .or(LedgerBadgeUserEntity::getBadgeId).in(matchedBadgeIds);
                    });
                } else if (numericKw != null) {
                    query.and(w -> {
                        w.eq(LedgerBadgeUserEntity::getUserId, numericKw)
                            .or(LedgerBadgeUserEntity::getBadgeId).eq(numericKw);
                    });
                } else if (!matchedBadgeIds.isEmpty()) {
                    query.in(LedgerBadgeUserEntity::getBadgeId, matchedBadgeIds);
                } else {
                    query.eq(LedgerBadgeUserEntity::getId, -1L);
                }
            }
        }

        applyOrder(query, form);
        return query;
    }

    private Long parsePositiveLong(String value) {
        try {
            long parsed = Long.parseLong(value);
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private void applyOrder(QueryWrapper query, LedgerBadgeUserQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "userId" -> query.orderBy(LedgerBadgeUserEntity::getUserId, asc);
                case "badgeId" -> query.orderBy(LedgerBadgeUserEntity::getBadgeId, asc);
                case "progressPercent" -> query.orderBy(LedgerBadgeUserEntity::getProgressPercent, asc);
                case "isUnlocked" -> query.orderBy(LedgerBadgeUserEntity::getIsUnlocked, asc);
                case "unlockedAt" -> query.orderBy(LedgerBadgeUserEntity::getUnlockedAt, asc);
                case "isWorn" -> query.orderBy(LedgerBadgeUserEntity::getIsWorn, asc);
                case "createdAt" -> query.orderBy(LedgerBadgeUserEntity::getCreatedAt, asc);
                default -> query.orderBy(LedgerBadgeUserEntity::getIsUnlocked, false);
            }
            query.orderBy(LedgerBadgeUserEntity::getId, false);
            return;
        }
        query.orderBy(LedgerBadgeUserEntity::getIsUnlocked, false)
            .orderBy(LedgerBadgeUserEntity::getProgressPercent, false)
            .orderBy(LedgerBadgeUserEntity::getId, false);
    }
}
