package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.mapper.LedgerWishMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerWishEntity;
import com.hpwtop.modules.ledger.model.form.LedgerWishForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishLinkQueryForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerWishDetailVO;
import com.hpwtop.modules.ledger.model.vo.LedgerWishSummary;
import com.hpwtop.modules.ledger.service.LedgerWishLinkService;
import com.hpwtop.modules.ledger.service.LedgerWishService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.UpdateEntity;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
public class LedgerWishServiceImpl implements LedgerWishService {
    private static final long DEFAULT_LEDGER_ID = 0L;
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    private static final Set<String> SOURCE_TYPES = Set.of("manual", "link_parse", "ai_photo");
    private static final Set<Integer> PRIORITIES = Set.of(1, 2, 3);
    private static final Set<String> PLAN_MODES = Set.of("monthly", "target_date");
    private static final Set<Integer> STATUSES = Set.of(1, 2, 3, 4, 5, 6);

    private final LedgerWishMapper mapper;
    private final DataScopeHelper dataScopeHelper;
    private final LedgerWishLinkService wishLinkService;
    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public Long add(Long operatorId, LedgerWishForm form) {
        requireUser(operatorId);
        if (form == null) {
            throw new HpwtopException("请求参数不能为空", 400);
        }

        LedgerWishEntity entity = validatedChanges(form, true);
        boolean admin = isAdminUser();
        long ownerUserId = (admin && form.getUserId() != null && form.getUserId() > 0)
            ? form.getUserId()
            : operatorId;
        dataScopeHelper.assertCanAccessUser(operatorId, ownerUserId);

        if (entity.getLedgerId() == null) {
            entity.setLedgerId(DEFAULT_LEDGER_ID);
        }
        if (entity.getProductUrl() == null) {
            entity.setProductUrl("");
        }
        if (entity.getCoverUrl() == null) {
            entity.setCoverUrl("");
        }
        if (!StringUtils.hasText(entity.getSourceType())) {
            entity.setSourceType("manual");
        }
        if (!StringUtils.hasText(entity.getCategoryCode())) {
            entity.setCategoryCode("digital_3c");
        }
        if (entity.getWishTag() == null) {
            entity.setWishTag("");
        }
        if (entity.getPriority() == null) {
            entity.setPriority(2);
        }
        if (!StringUtils.hasText(entity.getCurrencyCode())) {
            entity.setCurrencyCode("CNY");
        }
        if (entity.getInitialAmount() == null) {
            entity.setInitialAmount(BigDecimal.ZERO);
        }
        if (entity.getSavedAmount() == null) {
            entity.setSavedAmount(entity.getInitialAmount());
        }
        if (!StringUtils.hasText(entity.getPlanMode())) {
            entity.setPlanMode("monthly");
        }
        if (entity.getAutoTransferSurplus() == null) {
            entity.setAutoTransferSurplus(false);
        }
        if (entity.getIsPinnedHome() == null) {
            entity.setIsPinnedHome(false);
        }
        if (entity.getIsPriority() == null) {
            entity.setIsPriority(false);
        }
        if (entity.getDeclaration() == null) {
            entity.setDeclaration("");
        }
        if (entity.getStatus() == null) {
            entity.setStatus(1);
        }
        if (Integer.valueOf(5).equals(entity.getStatus()) && entity.getAchievedAt() == null) {
            entity.setAchievedAt(OffsetDateTime.now());
        }
        if (entity.getSortOrder() == null) {
            entity.setSortOrder(0);
        }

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
    public void update(Long operatorId, LedgerWishForm form) {
        requireUser(operatorId);
        if (form == null || form.getId() == null || form.getId() <= 0) {
            throw new HpwtopException("心愿 ID 无效", 400);
        }

        boolean admin = isAdminUser();
        LedgerWishEntity current = findWishForAccess(form.getId(), operatorId, admin);
        LedgerWishEntity changes = validatedChanges(form, false);

        if (Integer.valueOf(5).equals(changes.getStatus())
            && changes.getAchievedAt() == null
            && current.getAchievedAt() == null) {
            changes.setAchievedAt(OffsetDateTime.now());
        }

        if (admin && form.getUserId() != null && form.getUserId() > 0) {
            dataScopeHelper.assertCanAccessUser(operatorId, form.getUserId());
            changes.setUserId(form.getUserId());
        } else {
            changes.setUserId(null);
        }
        changes.setUpdatedBy(operatorId);

        LedgerWishEntity patch = UpdateEntity.ofNotNull(changes);
        mapper.updateByQuery(patch, true, activeWishes().eq(LedgerWishEntity::getId, current.getId()));
    }

    @Override
    @Transactional
    public Long saveWithLinks(Long operatorId, LedgerWishForm form) {
        requireUser(operatorId);
        if (form == null) {
            throw new HpwtopException("请求参数不能为空", 400);
        }
        Long wishId;
        if (form.getId() != null && form.getId() > 0) {
            update(operatorId, form);
            wishId = form.getId();
        } else {
            wishId = add(operatorId, form);
        }
        LedgerWishEntity savedWish = findWishForAccess(wishId, operatorId, isAdminUser());
        if (form.getLinks() != null) {
            wishLinkService.syncWishLinks(operatorId, savedWish.getUserId(), wishId, form.getLinks());
        }
        return wishId;
    }

    @Override
    @Transactional
    public void delete(Long operatorId, List<Long> ids) {
        requireUser(operatorId);
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new HpwtopException("ids 必须包含有效的心愿 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        QueryWrapper targetQuery = scopedWishes(operatorId).in(LedgerWishEntity::getId, targetIds);

        List<LedgerWishEntity> targets = mapper.selectListByQuery(targetQuery);
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分心愿记录不存在", 404);
        }

        LedgerWishEntity changes = new LedgerWishEntity();
        changes.setIsDeleted(true);
        changes.setUpdatedBy(operatorId);
        mapper.updateByQuery(changes, true, targetQuery);
    }

    @Override
    public LedgerWishEntity info(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("心愿 ID 无效", 400);
        }
        LedgerWishEntity entity = findWishForAccess(id, operatorId, isAdminUser());
        populateLedgerShortNames(List.of(entity));
        return entity;
    }

    @Override
    public LedgerWishDetailVO infoWithLinks(Long operatorId, Long id) {
        LedgerWishEntity wish = info(operatorId, id);
        LedgerWishDetailVO detail = new LedgerWishDetailVO();
        BeanUtils.copyProperties(wish, detail);
        LedgerWishLinkQueryForm query = new LedgerWishLinkQueryForm();
        query.setWishId(wish.getId());
        detail.setLinks(wishLinkService.list(operatorId, query));
        return detail;
    }

    @Override
    public List<LedgerWishEntity> list(Long operatorId, LedgerWishQueryForm form) {
        List<LedgerWishEntity> records = mapper.selectListByQuery(listQuery(operatorId, form, true));
        populateLedgerShortNames(records);
        return records;
    }

    @Override
    public PageResult<LedgerWishEntity> page(Long operatorId, LedgerWishQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        Page<LedgerWishEntity> result = mapper.paginate(page, size, listQuery(operatorId, form, true));
        populateLedgerShortNames(result.getRecords());
        return PageResult.of(result);
    }

    private void populateLedgerShortNames(List<LedgerWishEntity> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        Set<Long> ledgerIds = new HashSet<>();
        for (LedgerWishEntity item : records) {
            if (item.getLedgerId() != null && item.getLedgerId() > 0) {
                ledgerIds.add(item.getLedgerId());
            }
        }
        Map<Long, String> shortNameMap = LedgerBookLookup.resolveShortNames(jdbcTemplate, ledgerIds);
        for (LedgerWishEntity item : records) {
            if (item.getLedgerId() != null) {
                item.setLedgerShortName(shortNameMap.get(item.getLedgerId()));
            }
        }
    }

    @Override
    public LedgerWishSummary summary(Long operatorId, LedgerWishQueryForm form) {
        List<LedgerWishEntity> allMatched = mapper.selectListByQuery(listQuery(operatorId, form, false));
        long needCount = 0;
        long comparingCount = 0;
        long inProgressCount = 0;
        long fundedCount = 0;
        long achievedCount = 0;
        long cancelledCount = 0;
        BigDecimal totalTarget = BigDecimal.ZERO;
        BigDecimal totalSaved = BigDecimal.ZERO;

        Integer filterStatus = form != null ? form.getStatus() : null;
        for (LedgerWishEntity item : allMatched) {
            int st = item.getStatus() == null ? 1 : item.getStatus();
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
            if (filterStatus == null || filterStatus.equals(st)) {
                if (item.getTargetAmount() != null) {
                    totalTarget = totalTarget.add(item.getTargetAmount());
                }
                if (item.getSavedAmount() != null) {
                    totalSaved = totalSaved.add(item.getSavedAmount());
                }
            }
        }
        return new LedgerWishSummary(
            allMatched.size(),
            needCount,
            comparingCount,
            inProgressCount,
            fundedCount,
            achievedCount,
            cancelledCount,
            totalTarget,
            totalSaved);
    }

    private LedgerWishEntity findWishForAccess(Long id, Long operatorId, boolean admin) {
        QueryWrapper query = scopedWishes(operatorId).eq(LedgerWishEntity::getId, id);
        LedgerWishEntity entity = mapper.selectOneByQuery(query);
        if (entity == null) {
            throw new HpwtopException("心愿记录不存在", 404);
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

    private QueryWrapper activeWishes() {
        return QueryWrapper.create().eq(LedgerWishEntity::getIsDeleted, false);
    }

    private QueryWrapper scopedWishes(Long userId) {
        requireUser(userId);
        QueryWrapper query = activeWishes();
        dataScopeHelper.applyUserScope(query, userId, LedgerWishEntity::getUserId, LedgerWishEntity::getId);
        return query;
    }

    private QueryWrapper listQuery(Long operatorId, LedgerWishQueryForm form, boolean applyStatusFilter) {
        requireUser(operatorId);
        boolean admin = isAdminUser();
        QueryWrapper query = scopedWishes(operatorId);

        if (form != null) {
            if (admin && form.getUserId() != null) {
                if (form.getUserId() <= 0) {
                    throw new HpwtopException("用户 ID 无效", 400);
                }
                query.eq(LedgerWishEntity::getUserId, form.getUserId());
            }
            validateLedgerId(form.getLedgerId());
            validatePriority(form.getPriority());
            validateSourceType(form.getSourceType());
            validatePlanMode(form.getPlanMode());
            validateStatus(form.getStatus());

            query.eq(LedgerWishEntity::getLedgerId, form.getLedgerId(), form.getLedgerId() != null)
                .eq(LedgerWishEntity::getCategoryCode,
                    StringUtils.hasText(form.getCategoryCode()) ? form.getCategoryCode().strip() : null,
                    StringUtils.hasText(form.getCategoryCode()))
                .eq(LedgerWishEntity::getWishTag,
                    StringUtils.hasText(form.getWishTag()) ? form.getWishTag().strip() : null,
                    StringUtils.hasText(form.getWishTag()))
                .eq(LedgerWishEntity::getPriority, form.getPriority(), form.getPriority() != null)
                .eq(LedgerWishEntity::getSourceType,
                    StringUtils.hasText(form.getSourceType()) ? form.getSourceType().strip() : null,
                    StringUtils.hasText(form.getSourceType()))
                .eq(LedgerWishEntity::getPlanMode,
                    StringUtils.hasText(form.getPlanMode()) ? form.getPlanMode().strip() : null,
                    StringUtils.hasText(form.getPlanMode()))
                .eq(LedgerWishEntity::getIsPinnedHome, form.getIsPinnedHome(), form.getIsPinnedHome() != null)
                .eq(LedgerWishEntity::getIsPriority, form.getIsPriority(), form.getIsPriority() != null)
                .eq(LedgerWishEntity::getAutoTransferSurplus, form.getAutoTransferSurplus(),
                    form.getAutoTransferSurplus() != null);

            if (applyStatusFilter && form.getStatus() != null) {
                query.eq(LedgerWishEntity::getStatus, form.getStatus());
            }

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                query.and(w -> {
                    w.like(LedgerWishEntity::getWishName, kw)
                        .or(LedgerWishEntity::getDeclaration).like(kw)
                        .or(LedgerWishEntity::getProductUrl).like(kw);
                });
            }
        }
        applyOrder(query, form);
        return query;
    }

    private void applyOrder(QueryWrapper query, LedgerWishQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "priority" -> query.orderBy(LedgerWishEntity::getPriority, asc);
                case "targetAmount" -> query.orderBy(LedgerWishEntity::getTargetAmount, asc);
                case "savedAmount" -> query.orderBy(LedgerWishEntity::getSavedAmount, asc);
                case "status" -> query.orderBy(LedgerWishEntity::getStatus, asc);
                case "sortOrder" -> query.orderBy(LedgerWishEntity::getSortOrder, asc);
                case "targetDate" -> query.orderBy(LedgerWishEntity::getTargetDate, asc);
                case "createdAt" -> query.orderBy(LedgerWishEntity::getCreatedAt, asc);
                case "updatedAt" -> query.orderBy(LedgerWishEntity::getUpdatedAt, asc);
                case "id" -> query.orderBy(LedgerWishEntity::getId, asc);
                default -> query.orderBy(LedgerWishEntity::getIsPinnedHome, false)
                    .orderBy(LedgerWishEntity::getPriority, true)
                    .orderBy(LedgerWishEntity::getSortOrder, true);
            }
            query.orderBy(LedgerWishEntity::getId, false);
            return;
        }
        query.orderBy(LedgerWishEntity::getIsPinnedHome, false)
            .orderBy(LedgerWishEntity::getPriority, true)
            .orderBy(LedgerWishEntity::getSortOrder, true)
            .orderBy(LedgerWishEntity::getId, false);
    }

    private LedgerWishEntity validatedChanges(LedgerWishForm form, boolean creating) {
        LedgerWishEntity changes = new LedgerWishEntity();
        BeanUtils.copyProperties(form, changes);

        validateLedgerId(changes.getLedgerId());
        validateSourceType(changes.getSourceType());
        validatePriority(changes.getPriority());
        validatePlanMode(changes.getPlanMode());
        validateStatus(changes.getStatus());

        if (creating && !StringUtils.hasText(changes.getWishName())) {
            throw new HpwtopException("心愿名称必填", 400);
        }
        if (changes.getWishName() != null) {
            String name = changes.getWishName().strip();
            if (name.isEmpty()) {
                throw new HpwtopException("心愿名称不能为空", 400);
            }
            validateLength(name, 64, "心愿名称");
            changes.setWishName(name);
        }
        if (changes.getProductUrl() != null) {
            String url = changes.getProductUrl().strip();
            validateLength(url, 500, "商品链接");
            changes.setProductUrl(url);
        }
        if (changes.getCoverUrl() != null) {
            String url = changes.getCoverUrl().strip();
            validateLength(url, 500, "封面图 URL");
            changes.setCoverUrl(url);
        }
        if (changes.getSourceType() != null) {
            changes.setSourceType(StringUtils.hasText(changes.getSourceType())
                ? changes.getSourceType().strip() : null);
        }
        if (changes.getCategoryCode() != null) {
            String cat = changes.getCategoryCode().strip();
            validateLength(cat, 32, "心愿分类编码");
            changes.setCategoryCode(cat.isEmpty() ? null : cat);
        }
        if (changes.getWishTag() != null) {
            String tag = changes.getWishTag().strip();
            validateLength(tag, 64, "心愿标签");
            changes.setWishTag(tag);
        }
        if (changes.getCurrencyCode() != null) {
            String currency = changes.getCurrencyCode().strip().toUpperCase(Locale.ROOT);
            validateLength(currency, 8, "币种代码");
            changes.setCurrencyCode(currency.isEmpty() ? null : currency);
        }
        if (creating && changes.getTargetAmount() == null) {
            throw new HpwtopException("目标总金额必填", 400);
        }
        if (changes.getTargetAmount() != null) {
            validateAmount(changes.getTargetAmount(), "目标总金额", false);
        }
        if (changes.getInitialAmount() != null) {
            validateAmount(changes.getInitialAmount(), "初始启动资金", true);
        }
        if (changes.getSavedAmount() != null) {
            validateAmount(changes.getSavedAmount(), "当前已存金额", true);
        }
        if (changes.getMonthlySaveAmount() != null) {
            validateAmount(changes.getMonthlySaveAmount(), "每月计划存入金额", true);
        }
        if (changes.getPlanMode() != null) {
            changes.setPlanMode(StringUtils.hasText(changes.getPlanMode())
                ? changes.getPlanMode().strip() : null);
        }
        if (changes.getDeclaration() != null) {
            String decl = changes.getDeclaration().strip();
            validateLength(decl, 300, "心愿达成宣言");
            changes.setDeclaration(decl);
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

    private void validateSourceType(String sourceType) {
        if (StringUtils.hasText(sourceType) && !SOURCE_TYPES.contains(sourceType.strip())) {
            throw new HpwtopException("添加来源必须为 manual、link_parse 或 ai_photo", 400);
        }
    }

    private void validatePriority(Integer priority) {
        if (priority != null && !PRIORITIES.contains(priority)) {
            throw new HpwtopException("优先级必须为 1（高优先级）、2（日常心愿）或 3（长远梦想）", 400);
        }
    }

    private void validatePlanMode(String planMode) {
        if (StringUtils.hasText(planMode) && !PLAN_MODES.contains(planMode.strip())) {
            throw new HpwtopException("储蓄模式必须为 monthly 或 target_date", 400);
        }
    }

    private void validateStatus(Integer status) {
        if (status != null && !STATUSES.contains(status)) {
            throw new HpwtopException("心愿状态必须为 1（想要）、2（对比中）、3（进行中）、4（已存满）、5（已圆梦）或 6（已取消）", 400);
        }
    }

    private void validateLength(String value, int maxLength, String label) {
        if (value != null && value.codePointCount(0, value.length()) > maxLength) {
            throw new HpwtopException(label + "不能超过 " + maxLength + " 个字符", 400);
        }
    }
}
