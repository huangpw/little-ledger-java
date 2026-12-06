package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.mapper.LedgerAccountMapper;
import com.hpwtop.modules.ledger.mapper.LedgerTransferMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerTransferEntity;
import com.hpwtop.modules.ledger.model.form.LedgerTransferForm;
import com.hpwtop.modules.ledger.model.form.LedgerTransferQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerTransferSummary;
import com.hpwtop.modules.ledger.service.LedgerTransferService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.UpdateEntity;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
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
public class LedgerTransferServiceImpl implements LedgerTransferService {
    private static final long DEFAULT_LEDGER_ID = 0L;
    private static final String DEFAULT_TRANSFER_TYPE = "self_transfer";
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    private static final Set<String> SOURCE_TYPES = Set.of("manual", "ai_ocr", "shortcut", "import");
    private static final Set<String> BOTH_ACCOUNT_TYPES = Set.of("self_transfer", "credit_repay");
    private static final Set<String> IN_ONLY_TYPES = Set.of("transfer_in", "borrow_in");
    private static final Set<String> OUT_ONLY_TYPES = Set.of("transfer_out", "lend_out");
    private static final Set<String> TRANSFER_TYPES = Set.of(
        "self_transfer", "credit_repay", "transfer_in", "transfer_out", "borrow_in", "lend_out");

    private final LedgerTransferMapper mapper;
    private final LedgerAccountMapper accountMapper;
    private final DataScopeHelper dataScopeHelper;
    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public Long add(Long operatorId, LedgerTransferForm form) {
        requireUser(operatorId);
        if (form == null) {
            throw new HpwtopException("请求参数不能为空", 400);
        }
        LedgerTransferEntity entity = validatedChanges(form, true);
        String transferType = StringUtils.hasText(entity.getTransferType())
            ? entity.getTransferType()
            : DEFAULT_TRANSFER_TYPE;
        entity.setTransferType(transferType);

        Long fromAccountId = needsFromAccount(transferType) ? entity.getFromAccountId() : null;
        Long toAccountId = needsToAccount(transferType) ? entity.getToAccountId() : null;
        validateAccountPair(transferType, fromAccountId, toAccountId);

        boolean admin = isAdminUser();
        Long primaryAccountId = fromAccountId != null ? fromAccountId : toAccountId;
        String primaryLabel = fromAccountId != null ? "转出账户" : "转入账户";
        LedgerAccountEntity primaryAccount = findAccountForAccess(primaryAccountId, operatorId, admin, primaryLabel);
        long ownerUserId = primaryAccount.getUserId();
        if (admin && form.getUserId() != null && form.getUserId() > 0 && !form.getUserId().equals(ownerUserId)) {
            throw new HpwtopException(primaryLabel + "与所属用户不匹配", 400);
        }

        accountMapper.lockOwner(ownerUserId);
        LedgerAccountEntity fromAccount = fromAccountId != null
            ? findAccountForOwner(fromAccountId, ownerUserId, "转出账户")
            : null;
        LedgerAccountEntity toAccount = toAccountId != null
            ? findAccountForOwner(toAccountId, ownerUserId, "转入账户")
            : null;
        LedgerAccountEntity refAccount = fromAccount != null ? fromAccount : toAccount;

        BigDecimal feeAmount = needsFromAccount(transferType) && entity.getFeeAmount() != null
            ? entity.getFeeAmount()
            : BigDecimal.ZERO;
        entity.setFeeAmount(feeAmount);
        entity.setFromAccountId(fromAccountId);
        entity.setToAccountId(toAccountId);

        if (entity.getLedgerId() == null) {
            entity.setLedgerId(refAccount.getLedgerId() != null ? refAccount.getLedgerId() : DEFAULT_LEDGER_ID);
        }
        if (!StringUtils.hasText(entity.getCurrencyCode())) {
            entity.setCurrencyCode(
                StringUtils.hasText(refAccount.getCurrencyCode()) ? refAccount.getCurrencyCode() : "CNY");
        }
        if (entity.getTransferTime() == null) {
            entity.setTransferTime(OffsetDateTime.now());
        }
        if (entity.getTransferDate() == null) {
            entity.setTransferDate(entity.getTransferTime().toLocalDate());
        }
        if (!StringUtils.hasText(entity.getSourceType())) {
            entity.setSourceType("manual");
        }
        if (entity.getAttachmentUrls() == null) {
            entity.setAttachmentUrls(new ArrayList<>());
        }

        if (fromAccount != null) {
            BigDecimal fromDelta = entity.getAmount().add(feeAmount).negate();
            entity.setFromBalanceAfter(mapper.adjustAccountBalance(fromAccount.getId(), fromDelta, operatorId));
        } else {
            entity.setFromBalanceAfter(null);
        }
        if (toAccount != null) {
            entity.setToBalanceAfter(mapper.adjustAccountBalance(toAccount.getId(), entity.getAmount(), operatorId));
        } else {
            entity.setToBalanceAfter(null);
        }

        entity.setId(null);
        entity.setUserId(ownerUserId);
        entity.setCreatedBy(operatorId);
        entity.setUpdatedBy(operatorId);
        mapper.insertSelective(entity);
        return entity.getId();
    }

    @Override
    @Transactional
    public void update(Long operatorId, LedgerTransferForm form) {
        requireUser(operatorId);
        if (form == null || form.getId() == null || form.getId() <= 0) {
            throw new HpwtopException("转账记录 ID 无效", 400);
        }
        LedgerTransferEntity changes = validatedChanges(form, false);
        boolean admin = isAdminUser();

        LedgerTransferEntity existing = findTransferForAccess(changes.getId(), operatorId, admin);
        long ownerUserId = existing.getUserId();
        accountMapper.lockOwner(ownerUserId);
        LedgerTransferEntity current = findTransferForAccess(changes.getId(), operatorId, admin);

        String newType = StringUtils.hasText(changes.getTransferType())
            ? changes.getTransferType()
            : (StringUtils.hasText(current.getTransferType()) ? current.getTransferType() : DEFAULT_TRANSFER_TYPE);
        Long newFromId = needsFromAccount(newType)
            ? (changes.getFromAccountId() != null ? changes.getFromAccountId() : current.getFromAccountId())
            : null;
        Long newToId = needsToAccount(newType)
            ? (changes.getToAccountId() != null ? changes.getToAccountId() : current.getToAccountId())
            : null;
        validateAccountPair(newType, newFromId, newToId);

        if (newFromId != null) {
            findAccountForOwner(newFromId, ownerUserId, "转出账户");
        }
        if (newToId != null) {
            findAccountForOwner(newToId, ownerUserId, "转入账户");
        }

        BigDecimal oldAmount = current.getAmount();
        BigDecimal oldFee = current.getFeeAmount() != null ? current.getFeeAmount() : BigDecimal.ZERO;
        BigDecimal newAmount = changes.getAmount() != null ? changes.getAmount() : oldAmount;
        BigDecimal newFee = needsFromAccount(newType)
            ? (changes.getFeeAmount() != null ? changes.getFeeAmount() : oldFee)
            : BigDecimal.ZERO;
        changes.setTransferType(newType);
        changes.setFeeAmount(newFee);

        if (changes.getTransferTime() != null && changes.getTransferDate() == null) {
            changes.setTransferDate(changes.getTransferTime().toLocalDate());
        }

        // 合并计算所有受影响账户的净变动
        Map<Long, BigDecimal> deltas = new LinkedHashMap<>();
        if (current.getFromAccountId() != null) {
            addDelta(deltas, current.getFromAccountId(), oldAmount.add(oldFee));
        }
        if (current.getToAccountId() != null) {
            addDelta(deltas, current.getToAccountId(), oldAmount.negate());
        }
        if (newFromId != null) {
            addDelta(deltas, newFromId, newAmount.add(newFee).negate());
        }
        if (newToId != null) {
            addDelta(deltas, newToId, newAmount);
        }

        Map<Long, BigDecimal> latestBalances = new HashMap<>();
        for (Map.Entry<Long, BigDecimal> entry : deltas.entrySet()) {
            if (entry.getValue().signum() != 0) {
                BigDecimal updated = mapper.adjustAccountBalance(entry.getKey(), entry.getValue(), operatorId);
                latestBalances.put(entry.getKey(), updated);
            }
        }

        boolean accountsChanged = !Objects.equals(newFromId, current.getFromAccountId())
            || !Objects.equals(newToId, current.getToAccountId());
        if (accountsChanged || !latestBalances.isEmpty()) {
            changes.setFromBalanceAfter(newFromId == null
                ? null
                : (latestBalances.containsKey(newFromId) ? latestBalances.get(newFromId) : currentBalance(newFromId)));
            changes.setToBalanceAfter(newToId == null
                ? null
                : (latestBalances.containsKey(newToId) ? latestBalances.get(newToId) : currentBalance(newToId)));
        }

        changes.setFromAccountId(newFromId);
        changes.setToAccountId(newToId);
        changes.setUserId(null);
        changes.setUpdatedBy(operatorId);

        LedgerTransferEntity patch = UpdateEntity.ofNotNull(changes);
        if (newFromId == null) {
            patch.setFromAccountId(null);
            patch.setFromBalanceAfter(null);
        }
        if (newToId == null) {
            patch.setToAccountId(null);
            patch.setToBalanceAfter(null);
        }
        mapper.updateByQuery(patch, true, activeTransfers().eq(LedgerTransferEntity::getId, current.getId()));
    }

    @Override
    @Transactional
    public void delete(Long operatorId, List<Long> ids) {
        requireUser(operatorId);
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new HpwtopException("ids 必须包含有效的转账记录 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        QueryWrapper targetQuery = scopedTransfers(operatorId).in(LedgerTransferEntity::getId, targetIds);

        List<LedgerTransferEntity> targets = mapper.selectListByQuery(targetQuery);
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分转账记录不存在", 404);
        }

        Set<Long> ownerIds = new TreeSet<>();
        for (LedgerTransferEntity item : targets) {
            ownerIds.add(item.getUserId());
        }
        for (Long ownerId : ownerIds) {
            accountMapper.lockOwner(ownerId);
        }

        for (LedgerTransferEntity item : targets) {
            BigDecimal fee = item.getFeeAmount() != null ? item.getFeeAmount() : BigDecimal.ZERO;
            if (item.getFromAccountId() != null) {
                mapper.adjustAccountBalance(item.getFromAccountId(), item.getAmount().add(fee), operatorId);
            }
            if (item.getToAccountId() != null) {
                mapper.adjustAccountBalance(item.getToAccountId(), item.getAmount().negate(), operatorId);
            }
        }

        LedgerTransferEntity changes = new LedgerTransferEntity();
        changes.setIsDeleted(true);
        changes.setUpdatedBy(operatorId);
        mapper.updateByQuery(changes, true, targetQuery);
    }

    @Override
    public LedgerTransferEntity info(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("转账记录 ID 无效", 400);
        }
        LedgerTransferEntity entity = findTransferForAccess(id, operatorId, isAdminUser());
        populateAccountDetails(List.of(entity));
        return entity;
    }

    @Override
    public List<LedgerTransferEntity> list(Long operatorId, LedgerTransferQueryForm form) {
        List<LedgerTransferEntity> transfers = mapper.selectListByQuery(listQuery(operatorId, form));
        populateAccountDetails(transfers);
        return transfers;
    }

    @Override
    public PageResult<LedgerTransferEntity> page(Long operatorId, LedgerTransferQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        Page<LedgerTransferEntity> result = mapper.paginate(page, size, listQuery(operatorId, form));
        populateAccountDetails(result.getRecords());
        return PageResult.of(result);
    }

    @Override
    public LedgerTransferSummary summary(Long operatorId, LedgerTransferQueryForm form) {
        List<LedgerTransferEntity> transfers = mapper.selectListByQuery(listQuery(operatorId, form));
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalFee = BigDecimal.ZERO;
        for (LedgerTransferEntity item : transfers) {
            if (item.getAmount() != null) {
                totalAmount = totalAmount.add(item.getAmount());
            }
            if (item.getFeeAmount() != null) {
                totalFee = totalFee.add(item.getFeeAmount());
            }
        }
        return new LedgerTransferSummary(totalAmount, totalFee, transfers.size());
    }

    private boolean needsFromAccount(String transferType) {
        return BOTH_ACCOUNT_TYPES.contains(transferType) || OUT_ONLY_TYPES.contains(transferType);
    }

    private boolean needsToAccount(String transferType) {
        return BOTH_ACCOUNT_TYPES.contains(transferType) || IN_ONLY_TYPES.contains(transferType);
    }

    private void validateAccountPair(String transferType, Long fromAccountId, Long toAccountId) {
        if (needsFromAccount(transferType) && (fromAccountId == null || fromAccountId <= 0)) {
            throw new HpwtopException("当前转账类型必须选择转出账户", 400);
        }
        if (needsToAccount(transferType) && (toAccountId == null || toAccountId <= 0)) {
            throw new HpwtopException("当前转账类型必须选择转入账户", 400);
        }
        if (fromAccountId != null && toAccountId != null && fromAccountId.equals(toAccountId)) {
            throw new HpwtopException("转出账户与转入账户不能相同", 400);
        }
    }

    private void populateAccountDetails(List<LedgerTransferEntity> transfers) {
        if (transfers == null || transfers.isEmpty()) {
            return;
        }
        Set<Long> accountIds = new HashSet<>();
        Set<Long> ledgerIds = new HashSet<>();
        for (LedgerTransferEntity item : transfers) {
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
        Map<Long, LedgerAccountEntity> accountMap = new HashMap<>();
        if (!accountIds.isEmpty()) {
            for (LedgerAccountEntity acc : accountMapper.selectListByIds(accountIds)) {
                accountMap.put(acc.getId(), acc);
            }
        }
        Map<Long, String> shortNameMap = LedgerBookLookup.resolveShortNames(jdbcTemplate, ledgerIds);
        for (LedgerTransferEntity item : transfers) {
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

    private void addDelta(Map<Long, BigDecimal> deltas, Long accountId, BigDecimal delta) {
        deltas.merge(accountId, delta, BigDecimal::add);
    }

    private BigDecimal currentBalance(Long accountId) {
        LedgerAccountEntity acc = accountMapper.selectOneById(accountId);
        return acc != null ? acc.getCurrentBalance() : null;
    }

    private LedgerTransferEntity findTransferForAccess(Long id, Long operatorId, boolean admin) {
        QueryWrapper query = scopedTransfers(operatorId).eq(LedgerTransferEntity::getId, id);
        LedgerTransferEntity entity = mapper.selectOneByQuery(query);
        if (entity == null) {
            throw new HpwtopException("转账记录不存在", 404);
        }
        return entity;
    }

    private LedgerAccountEntity findAccountForAccess(Long accountId, Long operatorId, boolean admin, String label) {
        QueryWrapper query = QueryWrapper.create()
            .eq(LedgerAccountEntity::getId, accountId)
            .eq(LedgerAccountEntity::getIsDeleted, false);
        dataScopeHelper.applyUserScope(query, operatorId, LedgerAccountEntity::getUserId, LedgerAccountEntity::getId);
        LedgerAccountEntity account = accountMapper.selectOneByQuery(query);
        if (account == null || !Integer.valueOf(1).equals(account.getStatus())) {
            throw new HpwtopException(label + "不存在或已停用", 400);
        }
        return account;
    }

    private LedgerAccountEntity findAccountForOwner(Long accountId, Long ownerUserId, String label) {
        LedgerAccountEntity account = accountMapper.selectOneByQuery(
            QueryWrapper.create()
                .eq(LedgerAccountEntity::getId, accountId)
                .eq(LedgerAccountEntity::getUserId, ownerUserId, com.hpwtop.modules.ledger.security.LedgerBookScope.current() == null || com.hpwtop.modules.ledger.security.LedgerBookScope.current().personal())
                .eq(LedgerAccountEntity::getIsDeleted, false));
        if (account == null || !Integer.valueOf(1).equals(account.getStatus())) {
            throw new HpwtopException(label + "不存在、已停用或不属于同一用户", 400);
        }
        return account;
    }

    private boolean isAdminUser() {
        return HpwtopSecurityUtil.getCurrentUserType() == UserTypeEnum.ADMIN;
    }

    private void requireUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new HpwtopException("未登录", 401);
        }
    }

    private QueryWrapper activeTransfers() {
        return QueryWrapper.create().eq(LedgerTransferEntity::getIsDeleted, false);
    }

    private QueryWrapper scopedTransfers(Long userId) {
        requireUser(userId);
        QueryWrapper query = activeTransfers();
        dataScopeHelper.applyUserScope(query, userId, LedgerTransferEntity::getUserId, LedgerTransferEntity::getId);
        return query;
    }

    private QueryWrapper listQuery(Long operatorId, LedgerTransferQueryForm form) {
        requireUser(operatorId);
        boolean admin = isAdminUser();
        QueryWrapper query = scopedTransfers(operatorId);
        if (form != null) {
            if (admin && form.getUserId() != null) {
                if (form.getUserId() <= 0) {
                    throw new HpwtopException("用户 ID 无效", 400);
                }
                query.eq(LedgerTransferEntity::getUserId, form.getUserId());
            }
            validateLedgerId(form.getLedgerId());
            validateTransferType(form.getTransferType());
            validateSourceType(form.getSourceType());

            query.eq(LedgerTransferEntity::getLedgerId, form.getLedgerId(), form.getLedgerId() != null)
                .eq(LedgerTransferEntity::getTransferType,
                    StringUtils.hasText(form.getTransferType()) ? form.getTransferType().strip() : null,
                    StringUtils.hasText(form.getTransferType()))
                .eq(LedgerTransferEntity::getFromAccountId, form.getFromAccountId(), form.getFromAccountId() != null)
                .eq(LedgerTransferEntity::getToAccountId, form.getToAccountId(), form.getToAccountId() != null)
                .eq(LedgerTransferEntity::getSourceType, form.getSourceType(), StringUtils.hasText(form.getSourceType()))
                .ge(LedgerTransferEntity::getTransferDate, form.getStartDate(), form.getStartDate() != null)
                .le(LedgerTransferEntity::getTransferDate, form.getEndDate(), form.getEndDate() != null)
                .ge(LedgerTransferEntity::getAmount, form.getMinAmount(), form.getMinAmount() != null)
                .le(LedgerTransferEntity::getAmount, form.getMaxAmount(), form.getMaxAmount() != null);

            if (form.getAccountId() != null) {
                Long accId = form.getAccountId();
                query.and(w -> {
                    w.eq(LedgerTransferEntity::getFromAccountId, accId)
                        .or(LedgerTransferEntity::getToAccountId).eq(accId);
                });
            }

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                query.and(w -> {
                    w.like(LedgerTransferEntity::getRemark, kw);
                });
            }
        }
        applyOrder(query, form);
        return query;
    }

    private void applyOrder(QueryWrapper query, LedgerTransferQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "transferType" -> query.orderBy(LedgerTransferEntity::getTransferType, asc);
                case "amount" -> query.orderBy(LedgerTransferEntity::getAmount, asc);
                case "feeAmount" -> query.orderBy(LedgerTransferEntity::getFeeAmount, asc);
                case "transferTime" -> query.orderBy(LedgerTransferEntity::getTransferTime, asc);
                case "transferDate" -> query.orderBy(LedgerTransferEntity::getTransferDate, asc);
                case "createdAt" -> query.orderBy(LedgerTransferEntity::getCreatedAt, asc);
                case "updatedAt" -> query.orderBy(LedgerTransferEntity::getUpdatedAt, asc);
                case "id" -> query.orderBy(LedgerTransferEntity::getId, asc);
                default -> query.orderBy(LedgerTransferEntity::getTransferDate, false)
                    .orderBy(LedgerTransferEntity::getTransferTime, false);
            }
            query.orderBy(LedgerTransferEntity::getId, false);
            return;
        }
        query.orderBy(LedgerTransferEntity::getTransferDate, false)
            .orderBy(LedgerTransferEntity::getTransferTime, false)
            .orderBy(LedgerTransferEntity::getId, false);
    }

    private LedgerTransferEntity validatedChanges(LedgerTransferForm form, boolean creating) {
        LedgerTransferEntity changes = new LedgerTransferEntity();
        BeanUtils.copyProperties(form, changes);
        validateLedgerId(changes.getLedgerId());
        validateTransferType(changes.getTransferType());
        validateSourceType(changes.getSourceType());

        if (changes.getTransferType() != null) {
            changes.setTransferType(StringUtils.hasText(changes.getTransferType())
                ? changes.getTransferType().strip() : null);
        }
        if (changes.getFromAccountId() != null && changes.getFromAccountId() <= 0) {
            throw new HpwtopException("转出账户 ID 无效", 400);
        }
        if (changes.getToAccountId() != null && changes.getToAccountId() <= 0) {
            throw new HpwtopException("转入账户 ID 无效", 400);
        }
        if (creating && changes.getAmount() == null) {
            throw new HpwtopException("转账金额必填", 400);
        }
        if (changes.getAmount() != null) {
            validateAmount(changes.getAmount(), "转账金额", false);
        }
        if (changes.getFeeAmount() != null) {
            validateAmount(changes.getFeeAmount(), "转账手续费", true);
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
        validateLength(changes.getRemark(), 255, "备忘备注");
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

    private void validateAmount(BigDecimal value, String label, boolean allowZero) {
        boolean invalidSign = allowZero ? value.signum() < 0 : value.signum() <= 0;
        if (invalidSign || value.compareTo(MAX_AMOUNT) > 0 || value.stripTrailingZeros().scale() > 2) {
            String signRule = allowZero ? "不能为负数" : "必须大于 0";
            throw new HpwtopException(label + signRule + "，精确到分，且整数部分不能超过 12 位", 400);
        }
    }

    private void validateLedgerId(Long ledgerId) {
        if (ledgerId != null && ledgerId < DEFAULT_LEDGER_ID) {
            throw new HpwtopException("账本 ID 无效", 400);
        }
    }

    private void validateTransferType(String transferType) {
        if (StringUtils.hasText(transferType) && !TRANSFER_TYPES.contains(transferType.strip())) {
            throw new HpwtopException(
                "转账类型必须为 self_transfer、credit_repay、transfer_in、transfer_out、borrow_in 或 lend_out", 400);
        }
    }

    private void validateSourceType(String sourceType) {
        if (StringUtils.hasText(sourceType) && !SOURCE_TYPES.contains(sourceType.strip())) {
            throw new HpwtopException("录入来源必须为 manual、ai_ocr、shortcut 或 import", 400);
        }
    }

    private void validateLength(String value, int maxLength, String label) {
        if (value != null && value.codePointCount(0, value.length()) > maxLength) {
            throw new HpwtopException(label + "不能超过 " + maxLength + " 个字符", 400);
        }
    }
}
