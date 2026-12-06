package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.mapper.LedgerAccountMapper;
import com.hpwtop.modules.ledger.mapper.LedgerCategoryMapper;
import com.hpwtop.modules.ledger.mapper.LedgerRecordMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerCategoryEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerRecordEntity;
import com.hpwtop.modules.ledger.model.form.LedgerRecordForm;
import com.hpwtop.modules.ledger.model.form.LedgerRecordQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerRecordSummary;
import com.hpwtop.modules.ledger.service.LedgerRecordService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class LedgerRecordServiceImpl implements LedgerRecordService {
    private static final long SYSTEM_USER_ID = 0L;
    private static final long DEFAULT_LEDGER_ID = 0L;
    private static final int DIRECTION_EXPENSE = 1;
    private static final int DIRECTION_INCOME = 2;
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    private static final Set<String> SOURCE_TYPES = Set.of("manual", "ai_ocr", "shortcut", "import", "recurring");

    private final LedgerRecordMapper mapper;
    private final LedgerAccountMapper accountMapper;
    private final LedgerCategoryMapper categoryMapper;
    private final DataScopeHelper dataScopeHelper;
    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public Long add(Long operatorId, LedgerRecordForm form) {
        requireUser(operatorId);
        if (form == null) {
            throw new HpwtopException("请求参数不能为空", 400);
        }
        LedgerRecordEntity entity = validatedChanges(form, true);
        boolean admin = isAdminUser();

        LedgerAccountEntity account = findAccountForRecord(entity.getAccountId(), operatorId, admin);
        long ownerUserId = account.getUserId();
        if (admin && form.getUserId() != null && form.getUserId() > 0 && !form.getUserId().equals(ownerUserId)) {
            throw new HpwtopException("所选账户与所属用户不匹配", 400);
        }
        accountMapper.lockOwner(ownerUserId);
        account = findAccountForRecord(entity.getAccountId(), operatorId, admin);

        LedgerCategoryEntity category = findSelectableCategory(entity.getCategoryId(), ownerUserId, entity.getDirection());
        entity.setParentCategoryId(resolveParentCategoryId(category));

        if (entity.getLedgerId() == null) {
            entity.setLedgerId(account.getLedgerId() != null ? account.getLedgerId() : DEFAULT_LEDGER_ID);
        }
        if (!StringUtils.hasText(entity.getCurrencyCode())) {
            entity.setCurrencyCode(StringUtils.hasText(account.getCurrencyCode()) ? account.getCurrencyCode() : "CNY");
        }
        if (entity.getRecordTime() == null) {
            entity.setRecordTime(OffsetDateTime.now());
        }
        if (entity.getRecordDate() == null) {
            entity.setRecordDate(entity.getRecordTime().toLocalDate());
        }
        if (entity.getIncludeInTotal() == null) {
            entity.setIncludeInTotal(category.getIncludeInTotal() == null || category.getIncludeInTotal());
        }
        if (!StringUtils.hasText(entity.getSourceType())) {
            entity.setSourceType("manual");
        }
        if (entity.getAttachmentUrls() == null) {
            entity.setAttachmentUrls(new ArrayList<>());
        }

        BigDecimal delta = balanceDelta(entity.getDirection(), entity.getAmount());
        BigDecimal balanceAfter = mapper.adjustAccountBalance(account.getId(), delta, operatorId);
        entity.setBalanceAfter(balanceAfter);

        entity.setId(null);
        entity.setUserId(ownerUserId);
        entity.setCreatedBy(operatorId);
        entity.setUpdatedBy(operatorId);
        mapper.insertSelective(entity);
        return entity.getId();
    }

    @Override
    @Transactional
    public void update(Long operatorId, LedgerRecordForm form) {
        requireUser(operatorId);
        if (form == null || form.getId() == null || form.getId() <= 0) {
            throw new HpwtopException("记账流水 ID 无效", 400);
        }
        LedgerRecordEntity changes = validatedChanges(form, false);
        boolean admin = isAdminUser();

        LedgerRecordEntity existing = findRecordForAccess(changes.getId(), operatorId, admin);
        long ownerUserId = existing.getUserId();
        accountMapper.lockOwner(ownerUserId);
        LedgerRecordEntity current = findRecordForAccess(changes.getId(), operatorId, admin);

        int newDirection = changes.getDirection() != null ? changes.getDirection() : current.getDirection();
        BigDecimal newAmount = changes.getAmount() != null ? changes.getAmount() : current.getAmount();
        long newCategoryId = changes.getCategoryId() != null ? changes.getCategoryId() : current.getCategoryId();
        long newAccountId = changes.getAccountId() != null ? changes.getAccountId() : current.getAccountId();

        LedgerAccountEntity newAccount = findAccountForOwner(newAccountId, ownerUserId);
        if (changes.getCategoryId() != null || changes.getDirection() != null) {
            LedgerCategoryEntity category = findSelectableCategory(newCategoryId, ownerUserId, newDirection);
            changes.setParentCategoryId(resolveParentCategoryId(category));
        }

        if (changes.getRecordTime() != null && changes.getRecordDate() == null) {
            changes.setRecordDate(changes.getRecordTime().toLocalDate());
        }

        BigDecimal oldDelta = balanceDelta(current.getDirection(), current.getAmount());
        BigDecimal newDelta = balanceDelta(newDirection, newAmount);
        if (newAccountId == current.getAccountId()) {
            BigDecimal diff = newDelta.subtract(oldDelta);
            if (diff.signum() != 0) {
                BigDecimal balanceAfter = mapper.adjustAccountBalance(newAccount.getId(), diff, operatorId);
                changes.setBalanceAfter(balanceAfter);
            }
        } else {
            mapper.adjustAccountBalance(current.getAccountId(), oldDelta.negate(), operatorId);
            BigDecimal balanceAfter = mapper.adjustAccountBalance(newAccount.getId(), newDelta, operatorId);
            changes.setBalanceAfter(balanceAfter);
        }

        changes.setUserId(null);
        changes.setUpdatedBy(operatorId);
        mapper.update(changes, true);
    }

    @Override
    @Transactional
    public void delete(Long operatorId, List<Long> ids) {
        requireUser(operatorId);
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new HpwtopException("ids 必须包含有效的记账流水 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        QueryWrapper targetQuery = scopedRecords(operatorId).in(LedgerRecordEntity::getId, targetIds);

        List<LedgerRecordEntity> targets = mapper.selectListByQuery(targetQuery);
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分记账流水不存在", 404);
        }

        Set<Long> ownerIds = new TreeSet<>();
        for (LedgerRecordEntity record : targets) {
            ownerIds.add(record.getUserId());
        }
        for (Long ownerId : ownerIds) {
            accountMapper.lockOwner(ownerId);
        }

        // 回滚已删流水对账户余额的影响
        for (LedgerRecordEntity record : targets) {
            BigDecimal oldDelta = balanceDelta(record.getDirection(), record.getAmount());
            mapper.adjustAccountBalance(record.getAccountId(), oldDelta.negate(), operatorId);
        }

        LedgerRecordEntity changes = new LedgerRecordEntity();
        changes.setIsDeleted(true);
        changes.setUpdatedBy(operatorId);
        mapper.updateByQuery(changes, true, targetQuery);
    }

    @Override
    public LedgerRecordEntity info(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("记账流水 ID 无效", 400);
        }
        LedgerRecordEntity record = findRecordForAccess(id, operatorId, isAdminUser());
        populateDetails(List.of(record));
        return record;
    }

    @Override
    public List<LedgerRecordEntity> list(Long operatorId, LedgerRecordQueryForm form) {
        List<LedgerRecordEntity> records = mapper.selectListByQuery(listQuery(operatorId, form));
        populateDetails(records);
        return records;
    }

    @Override
    public PageResult<LedgerRecordEntity> page(Long operatorId, LedgerRecordQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        Page<LedgerRecordEntity> result = mapper.paginate(page, size, listQuery(operatorId, form));
        populateDetails(result.getRecords());
        return PageResult.of(result);
    }

    @Override
    public LedgerRecordSummary summary(Long operatorId, LedgerRecordQueryForm form) {
        List<LedgerRecordEntity> records = mapper.selectListByQuery(listQuery(operatorId, form));
        BigDecimal totalExpense = BigDecimal.ZERO;
        BigDecimal totalIncome = BigDecimal.ZERO;
        for (LedgerRecordEntity record : records) {
            if (!Boolean.TRUE.equals(record.getIncludeInTotal()) || record.getAmount() == null) {
                continue;
            }
            if (Integer.valueOf(DIRECTION_EXPENSE).equals(record.getDirection())) {
                totalExpense = totalExpense.add(record.getAmount());
            } else if (Integer.valueOf(DIRECTION_INCOME).equals(record.getDirection())) {
                totalIncome = totalIncome.add(record.getAmount());
            }
        }
        return new LedgerRecordSummary(totalExpense, totalIncome, totalIncome.subtract(totalExpense), records.size());
    }

    private void populateDetails(List<LedgerRecordEntity> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        Set<Long> categoryIds = new HashSet<>();
        Set<Long> accountIds = new HashSet<>();
        Set<Long> ledgerIds = new HashSet<>();
        for (LedgerRecordEntity record : records) {
            if (record.getCategoryId() != null) {
                categoryIds.add(record.getCategoryId());
            }
            if (record.getParentCategoryId() != null && record.getParentCategoryId() > 0) {
                categoryIds.add(record.getParentCategoryId());
            }
            if (record.getAccountId() != null) {
                accountIds.add(record.getAccountId());
            }
            if (record.getLedgerId() != null && record.getLedgerId() > 0) {
                ledgerIds.add(record.getLedgerId());
            }
        }
        Map<Long, String> ledgerShortNameMap = LedgerBookLookup.resolveShortNames(jdbcTemplate, ledgerIds);

        Map<Long, LedgerCategoryEntity> categoryMap = new HashMap<>();
        if (!categoryIds.isEmpty()) {
            for (LedgerCategoryEntity cat : categoryMapper.selectListByIds(categoryIds)) {
                categoryMap.put(cat.getId(), cat);
            }
        }

        Map<Long, LedgerAccountEntity> accountMap = new HashMap<>();
        if (!accountIds.isEmpty()) {
            for (LedgerAccountEntity acc : accountMapper.selectListByIds(accountIds)) {
                accountMap.put(acc.getId(), acc);
            }
        }

        for (LedgerRecordEntity record : records) {
            if (record.getLedgerId() != null && record.getLedgerId() > 0) {
                record.setLedgerShortName(ledgerShortNameMap.get(record.getLedgerId()));
            }
            LedgerCategoryEntity cat = categoryMap.get(record.getCategoryId());
            LedgerCategoryEntity parentCat = categoryMap.get(record.getParentCategoryId());
            if (cat != null) {
                record.setCategoryName(cat.getCategoryName());
                record.setCategoryIcon(cat.getIcon());
                record.setCategoryIconType(cat.getIconType());
                record.setCategoryIconColor(cat.getIconColor());
                record.setCategoryIconBgColor(cat.getIconBgColor());
            }
            if (parentCat != null && !parentCat.getId().equals(record.getCategoryId())) {
                record.setParentCategoryName(parentCat.getCategoryName());
            }
            LedgerAccountEntity acc = accountMap.get(record.getAccountId());
            if (acc != null) {
                record.setAccountName(acc.getAccountName());
                record.setAccountThemeColor(acc.getThemeColor());
                record.setAccountEffectiveIcon(acc.getIcon());
            }
        }
    }

    private LedgerRecordEntity findRecordForAccess(Long id, Long operatorId, boolean admin) {
        QueryWrapper query = scopedRecords(operatorId).eq(LedgerRecordEntity::getId, id);
        LedgerRecordEntity record = mapper.selectOneByQuery(query);
        if (record == null) {
            throw new HpwtopException("记账流水不存在", 404);
        }
        return record;
    }

    private LedgerAccountEntity findAccountForRecord(Long accountId, Long operatorId, boolean admin) {
        QueryWrapper query = QueryWrapper.create()
            .eq(LedgerAccountEntity::getId, accountId)
            .eq(LedgerAccountEntity::getIsDeleted, false);
        dataScopeHelper.applyUserScope(query, operatorId, LedgerAccountEntity::getUserId, LedgerAccountEntity::getId);
        LedgerAccountEntity account = accountMapper.selectOneByQuery(query);
        if (account == null || !Integer.valueOf(1).equals(account.getStatus())) {
            throw new HpwtopException("所选资金账户不存在或已停用", 400);
        }
        return account;
    }

    private LedgerAccountEntity findAccountForOwner(Long accountId, Long ownerUserId) {
        LedgerAccountEntity account = accountMapper.selectOneByQuery(
            QueryWrapper.create()
                .eq(LedgerAccountEntity::getId, accountId)
                .eq(LedgerAccountEntity::getUserId, ownerUserId, com.hpwtop.modules.ledger.security.LedgerBookScope.current() == null || com.hpwtop.modules.ledger.security.LedgerBookScope.current().personal())
                .eq(LedgerAccountEntity::getIsDeleted, false));
        if (account == null || !Integer.valueOf(1).equals(account.getStatus())) {
            throw new HpwtopException("所选资金账户不存在、已停用或不属于该用户", 400);
        }
        return account;
    }

    private LedgerCategoryEntity findSelectableCategory(Long categoryId, Long ownerUserId, int direction) {
        LedgerCategoryEntity category = categoryMapper.selectOneByQuery(
            QueryWrapper.create()
                .eq(LedgerCategoryEntity::getId, categoryId)
                .eq(LedgerCategoryEntity::getIsDeleted, false)
                .in(LedgerCategoryEntity::getUserId, List.of(SYSTEM_USER_ID, ownerUserId), com.hpwtop.modules.ledger.security.LedgerBookScope.current() == null || com.hpwtop.modules.ledger.security.LedgerBookScope.current().personal()));
        if (category == null || !Integer.valueOf(1).equals(category.getStatus())
            || !Boolean.TRUE.equals(category.getIsSelectable())) {
            throw new HpwtopException("请选择已启用且可选的收支分类", 400);
        }
        if (!Integer.valueOf(direction).equals(category.getDirection())) {
            throw new HpwtopException("所选分类与记账收支方向不一致", 400);
        }
        return category;
    }

    private Long resolveParentCategoryId(LedgerCategoryEntity category) {
        if (category.getLevel() != null && category.getLevel() <= 2) {
            return category.getId();
        }
        if (StringUtils.hasText(category.getAncestors())) {
            String[] parts = category.getAncestors().split(",");
            if (parts.length >= 3) {
                try {
                    return Long.valueOf(parts[2]);
                } catch (NumberFormatException ignored) {
                    // fallback below
                }
            }
        }
        return category.getParentId() != null ? category.getParentId() : 0L;
    }

    private BigDecimal balanceDelta(int direction, BigDecimal amount) {
        return direction == DIRECTION_EXPENSE ? amount.negate() : amount;
    }

    private boolean isAdminUser() {
        return HpwtopSecurityUtil.getCurrentUserType() == UserTypeEnum.ADMIN;
    }

    private void requireUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new HpwtopException("未登录", 401);
        }
    }

    private QueryWrapper activeRecords() {
        return QueryWrapper.create().eq(LedgerRecordEntity::getIsDeleted, false);
    }

    private QueryWrapper scopedRecords(Long userId) {
        requireUser(userId);
        QueryWrapper query = activeRecords();
        dataScopeHelper.applyUserScope(query, userId, LedgerRecordEntity::getUserId, LedgerRecordEntity::getId);
        return query;
    }

    private QueryWrapper listQuery(Long operatorId, LedgerRecordQueryForm form) {
        requireUser(operatorId);
        boolean admin = isAdminUser();
        QueryWrapper query = scopedRecords(operatorId);
        if (form != null) {
            if (admin && form.getUserId() != null) {
                if (form.getUserId() <= 0) {
                    throw new HpwtopException("用户 ID 无效", 400);
                }
                query.eq(LedgerRecordEntity::getUserId, form.getUserId());
            }
            validateLedgerId(form.getLedgerId());
            validateDirection(form.getDirection());
            validateSourceType(form.getSourceType());

            query.eq(LedgerRecordEntity::getLedgerId, form.getLedgerId(), form.getLedgerId() != null)
                .eq(LedgerRecordEntity::getDirection, form.getDirection(), form.getDirection() != null)
                .eq(LedgerRecordEntity::getCategoryId, form.getCategoryId(), form.getCategoryId() != null)
                .eq(LedgerRecordEntity::getParentCategoryId, form.getParentCategoryId(), form.getParentCategoryId() != null)
                .eq(LedgerRecordEntity::getAccountId, form.getAccountId(), form.getAccountId() != null)
                .eq(LedgerRecordEntity::getIncludeInTotal, form.getIncludeInTotal(), form.getIncludeInTotal() != null)
                .eq(LedgerRecordEntity::getSourceType, form.getSourceType(), StringUtils.hasText(form.getSourceType()))
                .ge(LedgerRecordEntity::getRecordDate, form.getStartDate(), form.getStartDate() != null)
                .le(LedgerRecordEntity::getRecordDate, form.getEndDate(), form.getEndDate() != null)
                .ge(LedgerRecordEntity::getAmount, form.getMinAmount(), form.getMinAmount() != null)
                .le(LedgerRecordEntity::getAmount, form.getMaxAmount(), form.getMaxAmount() != null);

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                query.and(w -> {
                    w.like(LedgerRecordEntity::getRemark, kw);
                });
            }
        }
        applyOrder(query, form);
        return query;
    }

    private void applyOrder(QueryWrapper query, LedgerRecordQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "amount" -> query.orderBy(LedgerRecordEntity::getAmount, asc);
                case "recordTime" -> query.orderBy(LedgerRecordEntity::getRecordTime, asc);
                case "recordDate" -> query.orderBy(LedgerRecordEntity::getRecordDate, asc);
                case "createdAt" -> query.orderBy(LedgerRecordEntity::getCreatedAt, asc);
                case "updatedAt" -> query.orderBy(LedgerRecordEntity::getUpdatedAt, asc);
                case "id" -> query.orderBy(LedgerRecordEntity::getId, asc);
                default -> query.orderBy(LedgerRecordEntity::getRecordDate, false)
                    .orderBy(LedgerRecordEntity::getRecordTime, false);
            }
            query.orderBy(LedgerRecordEntity::getId, false);
            return;
        }
        query.orderBy(LedgerRecordEntity::getRecordDate, false)
            .orderBy(LedgerRecordEntity::getRecordTime, false)
            .orderBy(LedgerRecordEntity::getId, false);
    }

    private LedgerRecordEntity validatedChanges(LedgerRecordForm form, boolean creating) {
        LedgerRecordEntity changes = new LedgerRecordEntity();
        BeanUtils.copyProperties(form, changes);
        validateLedgerId(changes.getLedgerId());
        validateDirection(changes.getDirection());
        validateSourceType(changes.getSourceType());

        if (creating && changes.getDirection() == null) {
            throw new HpwtopException("收支方向必填", 400);
        }
        if (creating && changes.getAmount() == null) {
            throw new HpwtopException("记账金额必填", 400);
        }
        if (changes.getAmount() != null) {
            if (changes.getAmount().signum() <= 0
                || changes.getAmount().compareTo(MAX_AMOUNT) > 0
                || changes.getAmount().stripTrailingZeros().scale() > 2) {
                throw new HpwtopException("记账金额必须大于 0，精确到分，且整数部分不能超过 12 位", 400);
            }
        }
        if (creating && (changes.getCategoryId() == null || changes.getCategoryId() <= 0)) {
            throw new HpwtopException("收支分类必填", 400);
        }
        if (changes.getCategoryId() != null && changes.getCategoryId() <= 0) {
            throw new HpwtopException("收支分类 ID 无效", 400);
        }
        if (creating && (changes.getAccountId() == null || changes.getAccountId() <= 0)) {
            throw new HpwtopException("资金账户必填", 400);
        }
        if (changes.getAccountId() != null && changes.getAccountId() <= 0) {
            throw new HpwtopException("资金账户 ID 无效", 400);
        }
        if (changes.getCurrencyCode() != null) {
            String currency = changes.getCurrencyCode().strip().toUpperCase(Locale.ROOT);
            if (currency.isEmpty()) {
                changes.setCurrencyCode(null);
            } else {
                validateLength(currency, 8, "币种代码");
                changes.setCurrencyCode(currency);
            }
        }
        if (changes.getSourceType() != null && !StringUtils.hasText(changes.getSourceType())) {
            changes.setSourceType(null);
        }
        validateLength(changes.getRemark(), 255, "备注");
        if (changes.getAttachmentUrls() != null) {
            List<String> cleaned = new ArrayList<>();
            for (String url : changes.getAttachmentUrls()) {
                if (StringUtils.hasText(url)) {
                    cleaned.add(url.strip());
                }
            }
            changes.setAttachmentUrls(cleaned);
        }
        return changes;
    }

    private void validateLedgerId(Long ledgerId) {
        if (ledgerId != null && ledgerId < DEFAULT_LEDGER_ID) {
            throw new HpwtopException("账本 ID 无效", 400);
        }
    }

    private void validateDirection(Integer direction) {
        if (direction != null && direction != DIRECTION_EXPENSE && direction != DIRECTION_INCOME) {
            throw new HpwtopException("收支方向必须为 1（支出）或 2（收入）", 400);
        }
    }

    private void validateSourceType(String sourceType) {
        if (StringUtils.hasText(sourceType) && !SOURCE_TYPES.contains(sourceType.strip())) {
            throw new HpwtopException("录入来源必须为 manual、ai_ocr、shortcut、import 或 recurring", 400);
        }
    }

    private void validateLength(String value, int maxLength, String label) {
        if (value != null && value.codePointCount(0, value.length()) > maxLength) {
            throw new HpwtopException(label + "不能超过 " + maxLength + " 个字符", 400);
        }
    }
}
