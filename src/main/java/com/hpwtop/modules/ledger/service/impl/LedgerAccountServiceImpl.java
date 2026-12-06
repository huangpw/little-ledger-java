package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.base.entity.sys.BaseSysUserEntity;
import com.hpwtop.modules.base.mapper.sys.BaseSysUserMapper;
import com.hpwtop.modules.ledger.mapper.LedgerAccountMapper;
import com.hpwtop.modules.ledger.mapper.LedgerAccountTypeMapper;
import com.hpwtop.modules.user.entity.UserInfoEntity;
import com.hpwtop.modules.user.mapper.UserInfoMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountTypeEntity;
import com.hpwtop.modules.ledger.model.form.LedgerAccountForm;
import com.hpwtop.modules.ledger.model.form.LedgerAccountQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerAccountGroup;
import com.hpwtop.modules.ledger.service.LedgerAccountService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.UpdateEntity;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class LedgerAccountServiceImpl implements LedgerAccountService {
    private static final long SHARED_LEDGER_ID = 0L;
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");

    private final LedgerAccountMapper mapper;
    private final LedgerAccountTypeMapper typeMapper;
    private final BaseSysUserMapper sysUserMapper;
    private final UserInfoMapper userInfoMapper;
    private final DataScopeHelper dataScopeHelper;
    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public Long add(Long userId, LedgerAccountForm form) {
        requireUser(userId);
        LedgerAccountEntity account = validateChanges(form, true);
        Long ownerUserId = (isAdminUser() && form.getUserId() != null && form.getUserId() > 0)
            ? form.getUserId()
            : userId;
        dataScopeHelper.assertCanAccessUser(userId, ownerUserId);
        lockForWrite(ownerUserId);
        LedgerAccountTypeEntity type = selectableType(account.getAccountTypeId());
        validateCreditFields(account, type);
        account.setParentTypeId(rootTypeId(type));
        if (account.getIncludeInNetWorth() == null) {
            account.setIncludeInNetWorth(type.getDefaultIncludeNetWorth());
        }
        if (account.getCurrentBalance() == null) {
            account.setCurrentBalance(account.getInitialBalance());
        }
        if (account.getLedgerId() == null) {
            account.setLedgerId(SHARED_LEDGER_ID);
        }
        if (account.getSortOrder() == null || account.getSortOrder() <= 0) {
            LedgerAccountEntity latest = mapper.selectOneByQuery(activeAccounts()
                .select(LedgerAccountEntity::getSortOrder)
                .eq(LedgerAccountEntity::getUserId, ownerUserId)
                .eq(LedgerAccountEntity::getLedgerId, account.getLedgerId())
                .orderBy(LedgerAccountEntity::getSortOrder, false)
                .limit(1));
            int maxSort = (latest != null && latest.getSortOrder() != null) ? latest.getSortOrder() : 0;
            account.setSortOrder(maxSort + 1);
        }
        if (Boolean.TRUE.equals(account.getIsDefault())) {
            mapper.clearDefault(ownerUserId, userId, null);
        }
        account.setId(null);
        account.setUserId(ownerUserId);
        account.setCreatedBy(userId);
        account.setUpdatedBy(userId);
        mapper.insertSelective(account);
        return account.getId();
    }

    @Override
    @Transactional
    public void update(Long userId, LedgerAccountForm form) {
        requireUser(userId);
        LedgerAccountEntity changes = validateChanges(form, false);
        LedgerAccountEntity existing = findAccount(userId, changes.getId());
        Long ownerUserId = existing.getUserId();
        lockForWrite(ownerUserId);
        LedgerAccountEntity account = findAccount(userId, changes.getId());

        Long typeId = changes.getAccountTypeId();
        boolean clearCreditFields = false;
        if (typeId != null && !typeId.equals(account.getAccountTypeId())) {
            LedgerAccountTypeEntity type = selectableType(typeId);
            validateCreditFields(changes, type);
            changes.setParentTypeId(rootTypeId(type));
            clearCreditFields = !Boolean.TRUE.equals(type.getIsCredit());
        } else if (hasCreditFields(changes)) {
            validateCreditFields(changes, typeMapper.selectOneById(account.getAccountTypeId()));
        }
        Boolean isDefault = changes.getIsDefault() == null ? account.getIsDefault() : changes.getIsDefault();
        if (Boolean.TRUE.equals(isDefault)) {
            mapper.clearDefault(ownerUserId, userId, account.getId());
        }

        // 不允许通过更新修改账户归属人
        changes.setUserId(null);
        changes.setUpdatedBy(userId);
        LedgerAccountEntity patch = UpdateEntity.ofNotNull(changes);
        if (form.isDailyProfitProvided() && changes.getDailyProfit() == null) {
            patch.setDailyProfit(null);
        }
        if (clearCreditFields || (form.isBillDayProvided() && changes.getBillDay() == null)) {
            patch.setBillDay(null);
        }
        if (clearCreditFields || (form.isRepayDayProvided() && changes.getRepayDay() == null)) {
            patch.setRepayDay(null);
        }
        if (clearCreditFields) {
            patch.setCreditLimit(BigDecimal.ZERO);
        }
        mapper.updateByQuery(patch, true,
            activeAccounts().eq(LedgerAccountEntity::getUserId, ownerUserId)
                .eq(LedgerAccountEntity::getId, account.getId()));
    }

    @Override
    @Transactional
    public void delete(Long userId, List<Long> ids) {
        requireUser(userId);
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new HpwtopException("ids 必须包含有效的账户 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        QueryWrapper targets = scopedAccounts(userId).in(LedgerAccountEntity::getId, targetIds);

        List<LedgerAccountEntity> accounts = mapper.selectListByQuery(targets);
        if (accounts.size() != targetIds.size()) {
            throw new HpwtopException("部分账户不存在", 404);
        }
        Set<Long> ownerIds = new TreeSet<>();
        for (LedgerAccountEntity item : accounts) {
            if (item.getUserId() != null) {
                ownerIds.add(item.getUserId());
            }
        }
        for (Long ownerId : ownerIds) {
            mapper.lockOwner(ownerId);
        }

        LedgerAccountEntity changes = new LedgerAccountEntity();
        changes.setIsDeleted(true);
        changes.setUpdatedBy(userId);
        if (mapper.updateByQuery(changes, true, targets) != targetIds.size()) {
            throw new HpwtopException("部分账户不存在", 404);
        }
    }

    @Override
    public LedgerAccountEntity info(Long userId, Long id) {
        LedgerAccountEntity account = findAccount(userId, id);
        populateTypeDetails(List.of(account));
        return account;
    }

    private LedgerAccountEntity findAccount(Long userId, Long id) {
        requireUser(userId);
        if (id == null || id <= 0) {
            throw new HpwtopException("账户 ID 无效", 400);
        }
        QueryWrapper query = scopedAccounts(userId).eq(LedgerAccountEntity::getId, id);
        LedgerAccountEntity account = mapper.selectOneByQuery(query);
        if (account == null) {
            throw new HpwtopException("账户不存在", 404);
        }
        return account;
    }

    @Override
    public List<LedgerAccountEntity> list(Long userId, LedgerAccountQueryForm form) {
        List<LedgerAccountEntity> accounts = mapper.selectListByQuery(listQuery(userId, form));
        populateTypeDetails(accounts);
        return accounts;
    }

    @Override
    public PageResult<LedgerAccountEntity> page(Long userId, LedgerAccountQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        Page<LedgerAccountEntity> result = mapper.paginate(page, size, listQuery(userId, form));
        populateTypeDetails(result.getRecords());
        return PageResult.of(result);
    }

    @Override
    public List<LedgerAccountGroup> tree(Long userId, LedgerAccountQueryForm form) {
        Map<Long, List<LedgerAccountEntity>> groups = new HashMap<>();
        for (LedgerAccountEntity account : list(userId, form)) {
            groups.computeIfAbsent(account.getParentTypeId(), ignored -> new ArrayList<>()).add(account);
        }
        if (groups.isEmpty()) {
            return List.of();
        }
        return typeMapper.selectListByIds(groups.keySet()).stream()
            .sorted(Comparator.comparing(LedgerAccountTypeEntity::getSortOrder)
                .thenComparing(LedgerAccountTypeEntity::getId))
            .map(type -> new LedgerAccountGroup(type.getId(), type.getTypeName(), groups.get(type.getId())))
            .toList();
    }

    private void populateTypeDetails(List<LedgerAccountEntity> accounts) {
        if (accounts == null || accounts.isEmpty()) {
            return;
        }
        Set<Long> typeIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        Set<Long> ledgerIds = new HashSet<>();
        for (LedgerAccountEntity account : accounts) {
            if (account.getAccountTypeId() != null) {
                typeIds.add(account.getAccountTypeId());
            }
            if (account.getParentTypeId() != null) {
                typeIds.add(account.getParentTypeId());
            }
            if (account.getUserId() != null && account.getUserId() > 0) {
                userIds.add(account.getUserId());
            }
            if (account.getLedgerId() != null && account.getLedgerId() > SHARED_LEDGER_ID) {
                ledgerIds.add(account.getLedgerId());
            }
        }
        Map<Long, LedgerAccountTypeEntity> typeMap = new HashMap<>();
        if (!typeIds.isEmpty()) {
            for (LedgerAccountTypeEntity type : typeMapper.selectListByIds(typeIds)) {
                typeMap.put(type.getId(), type);
            }
        }
        Map<Long, String> userNameMap = resolveUserNames(userIds);
        Map<Long, String> ledgerShortNameMap = resolveLedgerShortNames(ledgerIds);
        for (LedgerAccountEntity account : accounts) {
            LedgerAccountTypeEntity type = typeMap.get(account.getAccountTypeId());
            LedgerAccountTypeEntity parentType = typeMap.get(account.getParentTypeId());
            account.setUserName(userNameMap.get(account.getUserId()));
            if (account.getLedgerId() != null && account.getLedgerId() > SHARED_LEDGER_ID) {
                account.setLedgerShortName(ledgerShortNameMap.get(account.getLedgerId()));
            }
            account.setEffectiveIcon(StringUtils.hasText(account.getIcon())
                ? account.getIcon() : (type != null ? type.getIcon() : null));
            if (type != null) {
                account.setAccountTypeName(type.getTypeName());
                account.setIsCreditType(Boolean.TRUE.equals(type.getIsCredit()));
            }
            if (parentType != null) {
                account.setParentTypeName(parentType.getTypeName());
            }
        }
    }

    private Map<Long, String> resolveUserNames(Set<Long> userIds) {
        Map<Long, String> result = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return result;
        }
        for (BaseSysUserEntity user : sysUserMapper.selectListByIds(userIds)) {
            String displayName = firstNonBlank(user.getName(), user.getNickName(), user.getUsername());
            if (displayName != null) {
                result.put(user.getId(), displayName);
            }
        }
        Set<Long> remaining = new HashSet<>(userIds);
        remaining.removeAll(result.keySet());
        if (!remaining.isEmpty()) {
            for (UserInfoEntity appUser : userInfoMapper.selectListByIds(remaining)) {
                String displayName = firstNonBlank(appUser.getNickName(), appUser.getPhone());
                if (displayName != null) {
                    result.put(appUser.getId(), displayName);
                }
            }
        }
        return result;
    }

    private Map<Long, String> resolveLedgerShortNames(Set<Long> ledgerIds) {
        Map<Long, String> result = new HashMap<>();
        if (ledgerIds == null || ledgerIds.isEmpty() || jdbcTemplate == null) {
            return result;
        }
        String placeholders = String.join(",", java.util.Collections.nCopies(ledgerIds.size(), "?"));
        Object[] args = ledgerIds.toArray();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
            "SELECT id, COALESCE(NULLIF(BTRIM(short_name), ''), name) AS short_name "
                + "FROM ledger_book WHERE id IN (" + placeholders + ")",
            args);
        for (Map<String, Object> row : rows) {
            Object idObj = row.get("id");
            Object nameObj = row.get("short_name");
            if (idObj instanceof Number num && nameObj != null) {
                String shortName = nameObj.toString().strip();
                if (StringUtils.hasText(shortName)) {
                    result.put(num.longValue(), shortName);
                }
            }
        }
        return result;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.strip();
            }
        }
        return null;
    }

    private void lockForWrite(Long ownerUserId) {
        requireUser(ownerUserId);
        // 按类型树、账户所有者的顺序加锁，避免类型移动和账户写入交错。
        mapper.lockAccountTypes();
        mapper.lockOwner(ownerUserId);
    }

    private LedgerAccountTypeEntity selectableType(Long typeId) {
        LedgerAccountTypeEntity type = typeMapper.selectOneById(typeId);
        if (type == null || Boolean.TRUE.equals(type.getIsDeleted()) || type.getStatus() != 1
            || !Boolean.TRUE.equals(type.getIsSelectable()) || type.getParentId() == 0L) {
            throw new HpwtopException("请选择已启用且可选的账户类型明细", 400);
        }
        return type;
    }

    private Long rootTypeId(LedgerAccountTypeEntity type) {
        String[] path = type.getAncestors().split(",", 3);
        if (path.length < 2) {
            throw new HpwtopException("账户类型缺少一级分类", 400);
        }
        try {
            return Long.valueOf(path[1]);
        } catch (NumberFormatException e) {
            throw new HpwtopException("账户类型的一级分类无效", 400);
        }
    }

    private boolean isAdminUser() {
        return HpwtopSecurityUtil.getCurrentUserType() == UserTypeEnum.ADMIN;
    }

    private QueryWrapper activeAccounts() {
        return QueryWrapper.create().eq(LedgerAccountEntity::getIsDeleted, false);
    }

    private QueryWrapper scopedAccounts(Long userId) {
        requireUser(userId);
        QueryWrapper query = activeAccounts();
        dataScopeHelper.applyUserScope(query, userId, LedgerAccountEntity::getUserId, LedgerAccountEntity::getId);
        return query;
    }

    private void requireUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new HpwtopException("未登录", 401);
        }
    }

    private QueryWrapper listQuery(Long userId, LedgerAccountQueryForm form) {
        requireUser(userId);
        boolean admin = isAdminUser();
        QueryWrapper query = scopedAccounts(userId);
        if (form != null) {
            if (admin && form.getUserId() != null) {
                if (form.getUserId() <= 0) {
                    throw new HpwtopException("用户 ID 无效", 400);
                }
                query.eq(LedgerAccountEntity::getUserId, form.getUserId());
            }
            Long ledgerId = form.getLedgerId();
            validateLedgerId(ledgerId);
            validateTypeId(form.getAccountTypeId());
            validateTypeId(form.getParentTypeId());
            validateStatus(form.getStatus());
            if (ledgerId != null) {
                if (ledgerId == SHARED_LEDGER_ID) {
                    query.eq(LedgerAccountEntity::getLedgerId, SHARED_LEDGER_ID);
                } else {
                    query.eq(LedgerAccountEntity::getLedgerId, ledgerId);
                }
            }
            query.eq(LedgerAccountEntity::getParentTypeId, form.getParentTypeId(), form.getParentTypeId() != null)
                .eq(LedgerAccountEntity::getAccountTypeId, form.getAccountTypeId(), form.getAccountTypeId() != null)
                .eq(LedgerAccountEntity::getStatus, form.getStatus(), form.getStatus() != null)
                .eq(LedgerAccountEntity::getIncludeInNetWorth, form.getIncludeInNetWorth(), form.getIncludeInNetWorth() != null)
                .eq(LedgerAccountEntity::getIsDefault, form.getIsDefault(), form.getIsDefault() != null);
            if (StringUtils.hasText(form.getKeyWord())) {
                String keyword = form.getKeyWord().strip();
                query.and(w -> {
                    w.like(LedgerAccountEntity::getAccountName, keyword)
                        .or(LedgerAccountEntity::getInstitutionName).like(keyword)
                        .or(LedgerAccountEntity::getSubtitle).like(keyword);
                });
            }
        }
        applyOrder(query, form);
        return query;
    }

    private void applyOrder(QueryWrapper query, LedgerAccountQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "currentBalance" -> query.orderBy(LedgerAccountEntity::getCurrentBalance, asc);
                case "initialBalance" -> query.orderBy(LedgerAccountEntity::getInitialBalance, asc);
                case "sortOrder" -> query.orderBy(LedgerAccountEntity::getSortOrder, asc);
                case "status" -> query.orderBy(LedgerAccountEntity::getStatus, asc);
                case "createdAt" -> query.orderBy(LedgerAccountEntity::getCreatedAt, asc);
                case "updatedAt" -> query.orderBy(LedgerAccountEntity::getUpdatedAt, asc);
                case "id" -> query.orderBy(LedgerAccountEntity::getId, asc);
                default -> query.orderBy(LedgerAccountEntity::getSortOrder, false);
            }
            query.orderBy(LedgerAccountEntity::getId, false);
            return;
        }
        query.orderBy(LedgerAccountEntity::getSortOrder, false)
            .orderBy(LedgerAccountEntity::getId, false);
    }

    private LedgerAccountEntity validateChanges(LedgerAccountForm form, boolean creating) {
        LedgerAccountEntity changes = new LedgerAccountEntity();
        BeanUtils.copyProperties(form, changes);
        validateLedgerId(changes.getLedgerId());
        validateTypeId(changes.getAccountTypeId());
        validateStatus(changes.getStatus());
        if (creating && changes.getAccountTypeId() == null) {
            throw new HpwtopException("账户类型 ID 必填", 400);
        }
        String name = changes.getAccountName();
        if ((creating || name != null) && !StringUtils.hasText(name)) {
            throw new HpwtopException("账户名称不能为空", 400);
        }
        if (name != null) {
            changes.setAccountName(name.strip());
        }
        if (changes.getCurrencyCode() != null) {
            String currency = changes.getCurrencyCode().strip().toUpperCase(Locale.ROOT);
            if (currency.isEmpty()) {
                throw new HpwtopException("币种代码不能为空", 400);
            }
            changes.setCurrencyCode(currency);
        }
        validateLength(changes.getAccountName(), 64, "账户名称");
        validateLength(changes.getInstitutionName(), 64, "机构名称");
        validateLength(changes.getSubtitle(), 100, "副标题");
        validateLength(changes.getCardLastFour(), 8, "卡号末四位");
        validateLength(changes.getBadgeText(), 32, "标签");
        validateLength(changes.getStatusHint(), 64, "状态文案");
        validateLength(changes.getCurrencyCode(), 8, "币种代码");
        validateLength(changes.getIcon(), 128, "图标");
        validateLength(changes.getThemeColor(), 32, "主题色");
        validateLength(changes.getRemark(), 255, "备注");
        validateAmount(changes.getInitialBalance(), "初始余额");
        validateAmount(changes.getCurrentBalance(), "当前余额");
        validateAmount(changes.getDailyProfit(), "日收益");
        validateAmount(changes.getCreditLimit(), "信用额度");
        if (changes.getCreditLimit() != null && changes.getCreditLimit().signum() < 0) {
            throw new HpwtopException("信用额度不能为负数", 400);
        }
        validateDay(changes.getBillDay(), "账单日");
        validateDay(changes.getRepayDay(), "还款日");
        return changes;
    }

    private void validateLength(String value, int maxLength, String label) {
        if (value != null && value.codePointCount(0, value.length()) > maxLength) {
            throw new HpwtopException(label + "不能超过 " + maxLength + " 个字符", 400);
        }
    }

    private void validateAmount(BigDecimal amount, String label) {
        if (amount != null && (amount.abs().compareTo(MAX_AMOUNT) > 0 || amount.stripTrailingZeros().scale() > 2)) {
            throw new HpwtopException(label + "须精确到分，且整数部分不能超过 12 位", 400);
        }
    }

    private void validateDay(Integer day, String label) {
        if (day != null && (day < 1 || day > 31)) {
            throw new HpwtopException(label + "必须在 1 到 31 之间", 400);
        }
    }

    private boolean hasCreditFields(LedgerAccountEntity account) {
        return (account.getCreditLimit() != null && account.getCreditLimit().signum() > 0)
            || account.getBillDay() != null || account.getRepayDay() != null;
    }

    private void validateCreditFields(LedgerAccountEntity account, LedgerAccountTypeEntity type) {
        if (!Boolean.TRUE.equals(type.getIsCredit()) && hasCreditFields(account)) {
            throw new HpwtopException("只有信用类账户可以设置额度、账单日或还款日", 400);
        }
    }

    private void validateLedgerId(Long ledgerId) {
        if (ledgerId != null && ledgerId < SHARED_LEDGER_ID) {
            throw new HpwtopException("账本 ID 无效", 400);
        }
    }

    private void validateTypeId(Long typeId) {
        if (typeId != null && typeId <= 0) {
            throw new HpwtopException("账户类型 ID 无效", 400);
        }
    }

    private void validateStatus(Integer status) {
        if (status != null && status != 0 && status != 1) {
            throw new HpwtopException("状态必须为 0 或 1", 400);
        }
    }
}
