package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.mapper.LedgerAccountMapper;
import com.hpwtop.modules.ledger.mapper.LedgerWishMapper;
import com.hpwtop.modules.ledger.mapper.LedgerWishVaultMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerWishEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerWishVaultEntity;
import com.hpwtop.modules.ledger.model.form.LedgerWishVaultForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishVaultQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerWishVaultSummary;
import com.hpwtop.modules.ledger.service.LedgerWishVaultService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.UpdateEntity;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class LedgerWishVaultServiceImpl implements LedgerWishVaultService {
    private static final long DEFAULT_LEDGER_ID = 0L;
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    private static final Set<Integer> DIRECTIONS = Set.of(1, 2);
    private static final Set<String> SOURCE_TYPES = Set.of("manual", "initial", "auto_surplus", "weekly_plan");
    private static final Set<Integer> WISH_STATUSES = Set.of(1, 2, 3, 4, 5, 6);

    private final LedgerWishVaultMapper mapper;
    private final LedgerWishMapper wishMapper;
    private final LedgerAccountMapper accountMapper;
    private final DataScopeHelper dataScopeHelper;
    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public Long add(Long operatorId, LedgerWishVaultForm form) {
        requireUser(operatorId);
        if (form == null) {
            throw new HpwtopException("请求参数不能为空", 400);
        }

        LedgerWishVaultEntity entity = validatedChanges(form, true);
        boolean admin = isAdminUser();
        LedgerWishEntity wish = findWishForAccess(entity.getWishId(), operatorId, admin);
        long ownerUserId = wish.getUserId();

        if (entity.getFromAccountId() != null) {
            ensureAccountExists(entity.getFromAccountId(), ownerUserId, admin, "支出账户");
        }
        if (entity.getToAccountId() != null) {
            ensureAccountExists(entity.getToAccountId(), ownerUserId, admin, "存入/接收账户");
        }

        int direction = entity.getDirection() != null ? entity.getDirection() : 1;
        entity.setDirection(direction);
        if (entity.getLedgerId() == null) {
            entity.setLedgerId(wish.getLedgerId() != null ? wish.getLedgerId() : DEFAULT_LEDGER_ID);
        }
        if (!StringUtils.hasText(entity.getCurrencyCode())) {
            entity.setCurrencyCode(StringUtils.hasText(wish.getCurrencyCode()) ? wish.getCurrencyCode() : "CNY");
        }
        if (!StringUtils.hasText(entity.getSourceType())) {
            entity.setSourceType("manual");
        }
        if (entity.getEnableWeeklyPlan() == null) {
            entity.setEnableWeeklyPlan(false);
        }
        if (entity.getBizTime() == null) {
            entity.setBizTime(OffsetDateTime.now());
        }
        if (entity.getBizDate() == null) {
            entity.setBizDate(entity.getBizTime().toLocalDate());
        }
        if (entity.getNote() == null) {
            entity.setNote("");
        }

        BigDecimal delta = direction == 1 ? entity.getAmount() : entity.getAmount().negate();
        BigDecimal savedAfter = mapper.adjustWishSavedAmount(wish.getId(), delta, operatorId);
        entity.setSavedAmountAfter(savedAfter);

        entity.setId(null);
        entity.setUserId(ownerUserId);
        entity.setIsDeleted(false);
        entity.setCreatedBy(operatorId);
        entity.setUpdatedBy(operatorId);
        mapper.insertSelective(entity);
        return entity.getId();
    }

    @Override
    @Transactional
    public void update(Long operatorId, LedgerWishVaultForm form) {
        requireUser(operatorId);
        if (form == null || form.getId() == null || form.getId() <= 0) {
            throw new HpwtopException("金库记录 ID 无效", 400);
        }

        boolean admin = isAdminUser();
        LedgerWishVaultEntity current = findVaultForAccess(form.getId(), operatorId, admin);
        LedgerWishVaultEntity changes = validatedChanges(form, false);

        Long newWishId = changes.getWishId() != null ? changes.getWishId() : current.getWishId();
        LedgerWishEntity targetWish = findWishForAccess(newWishId, operatorId, admin);
        long ownerUserId = targetWish.getUserId();

        if (changes.getFromAccountId() != null) {
            ensureAccountExists(changes.getFromAccountId(), ownerUserId, admin, "支出账户");
        }
        if (changes.getToAccountId() != null) {
            ensureAccountExists(changes.getToAccountId(), ownerUserId, admin, "存入/接收账户");
        }

        int oldDir = current.getDirection() != null ? current.getDirection() : 1;
        int newDir = changes.getDirection() != null ? changes.getDirection() : oldDir;
        BigDecimal oldAmount = current.getAmount();
        BigDecimal newAmount = changes.getAmount() != null ? changes.getAmount() : oldAmount;

        BigDecimal oldDelta = oldDir == 1 ? oldAmount : oldAmount.negate();
        BigDecimal newDelta = newDir == 1 ? newAmount : newAmount.negate();

        Map<Long, BigDecimal> wishDeltas = new LinkedHashMap<>();
        wishDeltas.merge(current.getWishId(), oldDelta.negate(), BigDecimal::add);
        wishDeltas.merge(newWishId, newDelta, BigDecimal::add);

        BigDecimal latestSaved = current.getSavedAmountAfter();
        for (Map.Entry<Long, BigDecimal> entry : wishDeltas.entrySet()) {
            if (entry.getValue().signum() != 0) {
                BigDecimal updated = mapper.adjustWishSavedAmount(entry.getKey(), entry.getValue(), operatorId);
                if (Objects.equals(entry.getKey(), newWishId)) {
                    latestSaved = updated;
                }
            } else if (!Objects.equals(current.getWishId(), newWishId) && Objects.equals(entry.getKey(), newWishId)) {
                latestSaved = targetWish.getSavedAmount();
            }
        }

        if (changes.getBizTime() != null && changes.getBizDate() == null) {
            changes.setBizDate(changes.getBizTime().toLocalDate());
        }

        changes.setSavedAmountAfter(latestSaved);
        changes.setUserId(ownerUserId);
        changes.setUpdatedBy(operatorId);

        LedgerWishVaultEntity patch = UpdateEntity.ofNotNull(changes);
        if (form.getFromAccountId() == null && current.getFromAccountId() != null) {
            patch.setFromAccountId(null);
        }
        if (form.getToAccountId() == null && current.getToAccountId() != null) {
            patch.setToAccountId(null);
        }
        mapper.updateByQuery(patch, true, activeVaults().eq(LedgerWishVaultEntity::getId, current.getId()));
    }

    @Override
    @Transactional
    public void delete(Long operatorId, List<Long> ids) {
        requireUser(operatorId);
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new HpwtopException("ids 必须包含有效的金库记录 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        QueryWrapper targetQuery = scopedVaults(operatorId).in(LedgerWishVaultEntity::getId, targetIds);

        List<LedgerWishVaultEntity> targets = mapper.selectListByQuery(targetQuery);
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分心愿金库记录不存在", 404);
        }

        for (LedgerWishVaultEntity item : targets) {
            int dir = item.getDirection() != null ? item.getDirection() : 1;
            BigDecimal reverseDelta = dir == 1 ? item.getAmount().negate() : item.getAmount();
            mapper.adjustWishSavedAmount(item.getWishId(), reverseDelta, operatorId);
        }

        LedgerWishVaultEntity changes = new LedgerWishVaultEntity();
        changes.setIsDeleted(true);
        changes.setUpdatedBy(operatorId);
        mapper.updateByQuery(changes, true, targetQuery);
    }

    @Override
    public LedgerWishVaultEntity info(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("金库记录 ID 无效", 400);
        }
        LedgerWishVaultEntity entity = findVaultForAccess(id, operatorId, isAdminUser());
        populateDetails(List.of(entity));
        return entity;
    }

    @Override
    public List<LedgerWishVaultEntity> list(Long operatorId, LedgerWishVaultQueryForm form) {
        List<LedgerWishVaultEntity> records = mapper.selectListByQuery(listQuery(operatorId, form, true));
        populateDetails(records);
        return records;
    }

    @Override
    public PageResult<LedgerWishVaultEntity> page(Long operatorId, LedgerWishVaultQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        Page<LedgerWishVaultEntity> result = mapper.paginate(page, size, listQuery(operatorId, form, true));
        populateDetails(result.getRecords());
        return PageResult.of(result);
    }

    @Override
    public LedgerWishVaultSummary summary(Long operatorId, LedgerWishVaultQueryForm form) {
        List<LedgerWishVaultEntity> allMatched = mapper.selectListByQuery(listQuery(operatorId, form, false));
        populateDetails(allMatched);

        long needCount = 0;
        long comparingCount = 0;
        long inProgressCount = 0;
        long fundedCount = 0;
        long achievedCount = 0;
        long cancelledCount = 0;
        BigDecimal totalDeposit = BigDecimal.ZERO;
        BigDecimal totalWithdraw = BigDecimal.ZERO;

        Integer filterWishStatus = form != null ? form.getWishStatus() : null;
        for (LedgerWishVaultEntity item : allMatched) {
            int st = item.getWishStatus() == null ? 1 : item.getWishStatus();
            switch (st) {
                case 1 -> needCount++;
                case 2 -> comparingCount++;
                case 3 -> inProgressCount++;
                case 4 -> fundedCount++;
                case 5 -> achievedCount++;
                case 6 -> cancelledCount++;
                default -> {
                }
            }
            if (filterWishStatus == null || filterWishStatus.equals(st)) {
                if (Integer.valueOf(2).equals(item.getDirection())) {
                    if (item.getAmount() != null) {
                        totalWithdraw = totalWithdraw.add(item.getAmount());
                    }
                } else if (item.getAmount() != null) {
                    totalDeposit = totalDeposit.add(item.getAmount());
                }
            }
        }
        return new LedgerWishVaultSummary(
            allMatched.size(),
            needCount,
            comparingCount,
            inProgressCount,
            fundedCount,
            achievedCount,
            cancelledCount,
            totalDeposit,
            totalWithdraw);
    }

    private void populateDetails(List<LedgerWishVaultEntity> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        Set<Long> wishIds = new HashSet<>();
        Set<Long> accountIds = new HashSet<>();
        Set<Long> ledgerIds = new HashSet<>();
        for (LedgerWishVaultEntity item : records) {
            if (item.getWishId() != null) {
                wishIds.add(item.getWishId());
            }
            if (item.getFromAccountId() != null) {
                accountIds.add(item.getFromAccountId());
            }
            if (item.getToAccountId() != null) {
                accountIds.add(item.getToAccountId());
            }
            if (item.getLedgerId() != null && item.getLedgerId() > 0) {
                ledgerIds.add(item.getLedgerId());
            }
        }
        Map<Long, LedgerWishEntity> wishMap = new HashMap<>();
        if (!wishIds.isEmpty()) {
            for (LedgerWishEntity w : wishMapper.selectListByIds(wishIds)) {
                wishMap.put(w.getId(), w);
            }
        }
        Map<Long, LedgerAccountEntity> accountMap = new HashMap<>();
        if (!accountIds.isEmpty()) {
            for (LedgerAccountEntity acc : accountMapper.selectListByIds(accountIds)) {
                accountMap.put(acc.getId(), acc);
            }
        }
        Map<Long, String> shortNameMap = LedgerBookLookup.resolveShortNames(jdbcTemplate, ledgerIds);
        for (LedgerWishVaultEntity item : records) {
            LedgerWishEntity wish = wishMap.get(item.getWishId());
            if (wish != null) {
                item.setWishName(wish.getWishName());
                item.setWishStatus(wish.getStatus());
                item.setWishCoverUrl(wish.getCoverUrl());
            }
            LedgerAccountEntity fromAcc = accountMap.get(item.getFromAccountId());
            if (fromAcc != null) {
                item.setFromAccountName(fromAcc.getAccountName());
                item.setFromAccountThemeColor(fromAcc.getThemeColor());
            }
            LedgerAccountEntity toAcc = accountMap.get(item.getToAccountId());
            if (toAcc != null) {
                item.setToAccountName(toAcc.getAccountName());
                item.setToAccountThemeColor(toAcc.getThemeColor());
            }
            if (item.getLedgerId() != null) {
                item.setLedgerShortName(shortNameMap.get(item.getLedgerId()));
            }
        }
    }

    private LedgerWishVaultEntity findVaultForAccess(Long id, Long operatorId, boolean admin) {
        QueryWrapper query = scopedVaults(operatorId).eq(LedgerWishVaultEntity::getId, id);
        LedgerWishVaultEntity entity = mapper.selectOneByQuery(query);
        if (entity == null) {
            throw new HpwtopException("心愿金库记录不存在", 404);
        }
        return entity;
    }

    private LedgerWishEntity findWishForAccess(Long wishId, Long operatorId, boolean admin) {
        QueryWrapper query = QueryWrapper.create()
            .eq(LedgerWishEntity::getId, wishId)
            .eq(LedgerWishEntity::getIsDeleted, false);
        dataScopeHelper.applyUserScope(query, operatorId, LedgerWishEntity::getUserId, LedgerWishEntity::getId);
        LedgerWishEntity wish = wishMapper.selectOneByQuery(query);
        if (wish == null) {
            throw new HpwtopException("关联心愿商品不存在", 404);
        }
        return wish;
    }

    private void ensureAccountExists(Long accountId, Long ownerUserId, boolean admin, String label) {
        QueryWrapper query = QueryWrapper.create()
            .eq(LedgerAccountEntity::getId, accountId)
            .eq(LedgerAccountEntity::getIsDeleted, false);
        dataScopeHelper.applyUserScope(query, ownerUserId, LedgerAccountEntity::getUserId, LedgerAccountEntity::getId);
        LedgerAccountEntity acc = accountMapper.selectOneByQuery(query);
        if (acc == null) {
            throw new HpwtopException(label + "不存在", 400);
        }
    }

    private boolean isAdminUser() {
        return HpwtopSecurityUtil.getCurrentUserType() == UserTypeEnum.ADMIN;
    }

    private void requireUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new HpwtopException("未登录", 401);
        }
    }

    private QueryWrapper activeVaults() {
        return QueryWrapper.create().eq(LedgerWishVaultEntity::getIsDeleted, false);
    }

    private QueryWrapper scopedVaults(Long userId) {
        requireUser(userId);
        QueryWrapper query = activeVaults();
        dataScopeHelper.applyUserScope(query, userId, LedgerWishVaultEntity::getUserId, LedgerWishVaultEntity::getId);
        return query;
    }

    private QueryWrapper listQuery(Long operatorId, LedgerWishVaultQueryForm form, boolean applyWishStatusFilter) {
        requireUser(operatorId);
        boolean admin = isAdminUser();
        QueryWrapper query = scopedVaults(operatorId);

        if (form != null) {
            if (admin && form.getUserId() != null) {
                if (form.getUserId() <= 0) {
                    throw new HpwtopException("用户 ID 无效", 400);
                }
                query.eq(LedgerWishVaultEntity::getUserId, form.getUserId());
            }
            validateLedgerId(form.getLedgerId());
            validateDirection(form.getDirection());
            validateSourceType(form.getSourceType());
            validateWishStatus(form.getWishStatus());

            query.eq(LedgerWishVaultEntity::getLedgerId, form.getLedgerId(), form.getLedgerId() != null)
                .eq(LedgerWishVaultEntity::getWishId, form.getWishId(), form.getWishId() != null)
                .eq(LedgerWishVaultEntity::getDirection, form.getDirection(), form.getDirection() != null)
                .eq(LedgerWishVaultEntity::getSourceType,
                    StringUtils.hasText(form.getSourceType()) ? form.getSourceType().strip() : null,
                    StringUtils.hasText(form.getSourceType()))
                .ge(LedgerWishVaultEntity::getBizDate, form.getStartDate(), form.getStartDate() != null)
                .le(LedgerWishVaultEntity::getBizDate, form.getEndDate(), form.getEndDate() != null);

            if (form.getAccountId() != null) {
                Long accId = form.getAccountId();
                query.and(w -> {
                    w.eq(LedgerWishVaultEntity::getFromAccountId, accId)
                        .or(LedgerWishVaultEntity::getToAccountId).eq(accId);
                });
            }

            if (applyWishStatusFilter && form.getWishStatus() != null) {
                List<LedgerWishEntity> statusWishes = wishMapper.selectListByQuery(QueryWrapper.create()
                    .eq(LedgerWishEntity::getIsDeleted, false)
                    .eq(LedgerWishEntity::getStatus, form.getWishStatus()));
                Set<Long> statusWishIds = new HashSet<>();
                for (LedgerWishEntity w : statusWishes) {
                    if (w.getId() != null) {
                        statusWishIds.add(w.getId());
                    }
                }
                if (statusWishIds.isEmpty()) {
                    query.eq(LedgerWishVaultEntity::getId, -1L);
                } else {
                    query.in(LedgerWishVaultEntity::getWishId, statusWishIds);
                }
            }

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                List<LedgerWishEntity> matchedWishes = wishMapper.selectListByQuery(QueryWrapper.create()
                    .eq(LedgerWishEntity::getIsDeleted, false)
                    .like(LedgerWishEntity::getWishName, kw));
                Set<Long> matchedWishIds = new HashSet<>();
                for (LedgerWishEntity w : matchedWishes) {
                    if (w.getId() != null) {
                        matchedWishIds.add(w.getId());
                    }
                }
                if (!matchedWishIds.isEmpty()) {
                    query.and(w -> {
                        w.like(LedgerWishVaultEntity::getNote, kw)
                            .or(LedgerWishVaultEntity::getWishId).in(matchedWishIds);
                    });
                } else {
                    query.and(w -> {
                        w.like(LedgerWishVaultEntity::getNote, kw);
                    });
                }
            }
        }

        applyOrder(query, form);
        return query;
    }

    private void applyOrder(QueryWrapper query, LedgerWishVaultQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "amount" -> query.orderBy(LedgerWishVaultEntity::getAmount, asc);
                case "direction" -> query.orderBy(LedgerWishVaultEntity::getDirection, asc);
                case "bizTime" -> query.orderBy(LedgerWishVaultEntity::getBizTime, asc);
                case "bizDate" -> query.orderBy(LedgerWishVaultEntity::getBizDate, asc);
                case "createdAt" -> query.orderBy(LedgerWishVaultEntity::getCreatedAt, asc);
                case "updatedAt" -> query.orderBy(LedgerWishVaultEntity::getUpdatedAt, asc);
                case "id" -> query.orderBy(LedgerWishVaultEntity::getId, asc);
                default -> query.orderBy(LedgerWishVaultEntity::getBizTime, false);
            }
            query.orderBy(LedgerWishVaultEntity::getId, false);
            return;
        }
        query.orderBy(LedgerWishVaultEntity::getBizTime, false)
            .orderBy(LedgerWishVaultEntity::getId, false);
    }

    private LedgerWishVaultEntity validatedChanges(LedgerWishVaultForm form, boolean creating) {
        LedgerWishVaultEntity changes = new LedgerWishVaultEntity();
        BeanUtils.copyProperties(form, changes);

        validateLedgerId(changes.getLedgerId());
        validateDirection(changes.getDirection());
        validateSourceType(changes.getSourceType());

        if (creating && (changes.getWishId() == null || changes.getWishId() <= 0)) {
            throw new HpwtopException("关联心愿商品必选", 400);
        }
        if (changes.getWishId() != null && changes.getWishId() <= 0) {
            throw new HpwtopException("心愿商品 ID 无效", 400);
        }
        if (creating && changes.getAmount() == null) {
            throw new HpwtopException("存入/转出金额必填", 400);
        }
        if (changes.getAmount() != null) {
            validateAmount(changes.getAmount(), "存入/转出金额");
        }
        if (changes.getFromAccountId() != null && changes.getFromAccountId() <= 0) {
            throw new HpwtopException("支出账户 ID 无效", 400);
        }
        if (changes.getToAccountId() != null && changes.getToAccountId() <= 0) {
            throw new HpwtopException("存入/接收账户 ID 无效", 400);
        }
        if (changes.getCurrencyCode() != null) {
            String currency = changes.getCurrencyCode().strip().toUpperCase(Locale.ROOT);
            validateLength(currency, 8, "币种代码");
            changes.setCurrencyCode(currency.isEmpty() ? null : currency);
        }
        if (changes.getSourceType() != null) {
            changes.setSourceType(StringUtils.hasText(changes.getSourceType())
                ? changes.getSourceType().strip() : null);
        }
        if (changes.getNote() != null) {
            String note = changes.getNote().strip();
            validateLength(note, 255, "心愿存入便签");
            changes.setNote(note);
        }
        return changes;
    }

    private void validateAmount(BigDecimal value, String label) {
        if (value.signum() <= 0 || value.compareTo(MAX_AMOUNT) > 0 || value.stripTrailingZeros().scale() > 2) {
            throw new HpwtopException(label + "必须大于 0，精确到分，且整数部分不能超过 12 位", 400);
        }
    }

    private void validateLedgerId(Long ledgerId) {
        if (ledgerId != null && ledgerId < DEFAULT_LEDGER_ID) {
            throw new HpwtopException("账本 ID 无效", 400);
        }
    }

    private void validateDirection(Integer direction) {
        if (direction != null && !DIRECTIONS.contains(direction)) {
            throw new HpwtopException("资金流向必须为 1（存入金库）或 2（金库转出）", 400);
        }
    }

    private void validateSourceType(String sourceType) {
        if (StringUtils.hasText(sourceType) && !SOURCE_TYPES.contains(sourceType.strip())) {
            throw new HpwtopException("资金来源必须为 manual、initial、auto_surplus 或 weekly_plan", 400);
        }
    }

    private void validateWishStatus(Integer wishStatus) {
        if (wishStatus != null && !WISH_STATUSES.contains(wishStatus)) {
            throw new HpwtopException("心愿状态必须为 1~6", 400);
        }
    }

    private void validateLength(String value, int maxLength, String label) {
        if (value != null && value.codePointCount(0, value.length()) > maxLength) {
            throw new HpwtopException(label + "不能超过 " + maxLength + " 个字符", 400);
        }
    }
}
