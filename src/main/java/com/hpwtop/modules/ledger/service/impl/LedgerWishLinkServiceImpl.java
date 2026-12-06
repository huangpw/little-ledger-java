package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.mapper.LedgerWishLinkMapper;
import com.hpwtop.modules.ledger.mapper.LedgerWishMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerWishEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerWishLinkEntity;
import com.hpwtop.modules.ledger.model.form.LedgerWishLinkForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishLinkQueryForm;
import com.hpwtop.modules.ledger.service.LedgerWishLinkService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.UpdateEntity;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class LedgerWishLinkServiceImpl implements LedgerWishLinkService {
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    private static final Set<Integer> STATUSES = Set.of(0, 1);

    private final LedgerWishLinkMapper mapper;
    private final LedgerWishMapper wishMapper;
    private final DataScopeHelper dataScopeHelper;

    @Override
    @Transactional
    public Long add(Long operatorId, LedgerWishLinkForm form) {
        requireUser(operatorId);
        if (form == null) {
            throw new HpwtopException("请求参数不能为空", 400);
        }
        if (form.getWishId() == null || form.getWishId() <= 0) {
            throw new HpwtopException("关联心愿 ID 无效", 400);
        }

        LedgerWishEntity wish = findAccessibleWish(form.getWishId(), operatorId);
        LedgerWishLinkEntity entity = validatedChanges(form, true);

        if (Boolean.TRUE.equals(entity.getIsPrimary())) {
            clearPrimaryForWish(wish.getId(), null);
        }
        applyCreateDefaults(entity, wish.getUserId(), wish.getUserType(), wish.getLedgerId(), wish.getId(), 0);
        mapper.insertSelective(entity);
        return entity.getId();
    }

    @Override
    @Transactional
    public void update(Long operatorId, LedgerWishLinkForm form) {
        requireUser(operatorId);
        if (form == null || form.getId() == null || form.getId() <= 0) {
            throw new HpwtopException("商品链接 ID 无效", 400);
        }

        LedgerWishLinkEntity current = findLinkForAccess(form.getId(), operatorId);
        Long targetWishId = (form.getWishId() != null && form.getWishId() > 0)
            ? form.getWishId()
            : current.getWishId();
        LedgerWishEntity wish = findAccessibleWish(targetWishId, operatorId);

        LedgerWishLinkEntity changes = validatedChanges(form, false);
        changes.setWishId(wish.getId());
        changes.setUserId(wish.getUserId());
        if (wish.getLedgerId() != null) {
            changes.setLedgerId(wish.getLedgerId());
        }
        if (StringUtils.hasText(wish.getUserType())) {
            changes.setUserType(wish.getUserType());
        }

        if (Boolean.TRUE.equals(changes.getIsPrimary())) {
            clearPrimaryForWish(wish.getId(), current.getId());
        }
        if (changes.getPrice() != null && changes.getPriceUpdatedAt() == null) {
            changes.setPriceUpdatedAt(OffsetDateTime.now());
        }

        LedgerWishLinkEntity patch = UpdateEntity.ofNotNull(changes);
        mapper.updateByQuery(patch, true, activeLinks().eq(LedgerWishLinkEntity::getId, current.getId()));
    }

    @Override
    @Transactional
    public void delete(Long operatorId, List<Long> ids) {
        requireUser(operatorId);
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new HpwtopException("ids 必须包含有效的商品链接 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        QueryWrapper targetQuery = scopedLinks(operatorId).in(LedgerWishLinkEntity::getId, targetIds);

        List<LedgerWishLinkEntity> targets = mapper.selectListByQuery(targetQuery);
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分商品链接记录不存在", 404);
        }

        LedgerWishLinkEntity changes = new LedgerWishLinkEntity();
        changes.setIsDeleted(true);
        changes.setIsPrimary(false);
        mapper.updateByQuery(changes, true, targetQuery);
    }

    @Override
    public LedgerWishLinkEntity info(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("商品链接 ID 无效", 400);
        }
        return findLinkForAccess(id, operatorId);
    }

    @Override
    public List<LedgerWishLinkEntity> list(Long operatorId, LedgerWishLinkQueryForm form) {
        return mapper.selectListByQuery(listQuery(operatorId, form));
    }

    @Override
    public PageResult<LedgerWishLinkEntity> page(Long operatorId, LedgerWishLinkQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        Page<LedgerWishLinkEntity> result = mapper.paginate(page, size, listQuery(operatorId, form));
        return PageResult.of(result);
    }

    @Override
    @Transactional
    public void syncWishLinks(
        Long operatorId,
        Long ownerUserId,
        Long wishId,
        List<LedgerWishLinkForm> links
    ) {
        requireUser(operatorId);
        if (wishId == null || wishId <= 0) {
            throw new HpwtopException("关联心愿 ID 无效", 400);
        }
        if (links == null) {
            return;
        }

        LedgerWishEntity wish = wishMapper.selectOneById(wishId);
        Long resolvedUserId = (wish != null && wish.getUserId() != null) ? wish.getUserId() : ownerUserId;
        String resolvedUserType = wish != null ? wish.getUserType() : null;
        Long resolvedLedgerId = wish != null ? wish.getLedgerId() : null;

        List<LedgerWishLinkEntity> existingList = mapper.selectListByQuery(
            activeLinks().eq(LedgerWishLinkEntity::getWishId, wishId));
        Map<Long, LedgerWishLinkEntity> existingMap = new HashMap<>();
        for (LedgerWishLinkEntity item : existingList) {
            existingMap.put(item.getId(), item);
        }

        // 先清除旧主选标记，避免同步期间触发 uk_wish_link_primary 唯一索引冲突。
        clearPrimaryForWish(wishId, null);

        Set<Long> retainedIds = new HashSet<>();
        boolean primaryAssigned = false;

        for (int i = 0; i < links.size(); i++) {
            LedgerWishLinkForm itemForm = links.get(i);
            if (itemForm == null) {
                continue;
            }
            // 忽略完全空白的占位行
            boolean hasAnyContent = StringUtils.hasText(itemForm.getProductUrl())
                || StringUtils.hasText(itemForm.getPlatformName())
                || StringUtils.hasText(itemForm.getProductTitle())
                || StringUtils.hasText(itemForm.getShopName())
                || itemForm.getPrice() != null;
            if (!hasAnyContent) {
                continue;
            }

            boolean wantPrimary = Boolean.TRUE.equals(itemForm.getIsPrimary()) && !primaryAssigned;
            if (wantPrimary) {
                primaryAssigned = true;
            }

            Long linkId = itemForm.getId();
            if (linkId != null && existingMap.containsKey(linkId)) {
                LedgerWishLinkEntity changes = validatedChanges(itemForm, true);
                changes.setId(null);
                changes.setWishId(wishId);
                changes.setUserId(resolvedUserId);
                if (resolvedLedgerId != null) {
                    changes.setLedgerId(resolvedLedgerId);
                }
                if (StringUtils.hasText(resolvedUserType)) {
                    changes.setUserType(resolvedUserType);
                }
                changes.setIsPrimary(wantPrimary);
                if (changes.getSortOrder() == null) {
                    changes.setSortOrder((i + 1) * 10);
                }
                if (changes.getPrice() != null && changes.getPriceUpdatedAt() == null) {
                    changes.setPriceUpdatedAt(OffsetDateTime.now());
                }
                LedgerWishLinkEntity patch = UpdateEntity.ofNotNull(changes);
                mapper.updateByQuery(patch, true, activeLinks().eq(LedgerWishLinkEntity::getId, linkId));
                retainedIds.add(linkId);
            } else {
                LedgerWishLinkEntity entity = validatedChanges(itemForm, true);
                entity.setIsPrimary(wantPrimary);
                applyCreateDefaults(entity, resolvedUserId, resolvedUserType, resolvedLedgerId, wishId, (i + 1) * 10);
                mapper.insertSelective(entity);
            }
        }

        // 逻辑删除本次提交中已移除的旧链接
        List<Long> toDeleteIds = existingMap.keySet().stream()
            .filter(id -> !retainedIds.contains(id))
            .toList();
        if (!toDeleteIds.isEmpty()) {
            LedgerWishLinkEntity deleted = new LedgerWishLinkEntity();
            deleted.setIsDeleted(true);
            deleted.setIsPrimary(false);
            mapper.updateByQuery(
                deleted,
                true,
                activeLinks().eq(LedgerWishLinkEntity::getWishId, wishId)
                    .in(LedgerWishLinkEntity::getId, toDeleteIds));
        }
    }

    private void applyCreateDefaults(
        LedgerWishLinkEntity entity,
        Long ownerUserId,
        String ownerUserType,
        Long ledgerId,
        Long wishId,
        int defaultSortOrder
    ) {
        if (!StringUtils.hasText(entity.getPlatformCode())) {
            entity.setPlatformCode("other");
        }
        if (entity.getPlatformName() == null) {
            entity.setPlatformName("");
        }
        if (entity.getShareText() == null) {
            entity.setShareText("");
        }
        if (entity.getProductTitle() == null) {
            entity.setProductTitle("");
        }
        if (entity.getShopName() == null) {
            entity.setShopName("");
        }
        if (entity.getSpecDesc() == null) {
            entity.setSpecDesc("");
        }
        if (!StringUtils.hasText(entity.getCurrencyCode())) {
            entity.setCurrencyCode("CNY");
        }
        if (entity.getPrice() != null && entity.getPriceUpdatedAt() == null) {
            entity.setPriceUpdatedAt(OffsetDateTime.now());
        }
        if (entity.getIsPrimary() == null) {
            entity.setIsPrimary(false);
        }
        if (entity.getSortOrder() == null) {
            entity.setSortOrder(defaultSortOrder);
        }
        if (entity.getStatus() == null) {
            entity.setStatus(1);
        }
        if (entity.getRemark() == null) {
            entity.setRemark("");
        }
        entity.setId(null);
        entity.setUserId(ownerUserId);
        if (StringUtils.hasText(ownerUserType)) {
            entity.setUserType(ownerUserType);
        }
        if (ledgerId != null) {
            entity.setLedgerId(ledgerId);
        }
        entity.setWishId(wishId);
        entity.setIsDeleted(false);
    }

    private void clearPrimaryForWish(Long wishId, Long excludeId) {
        QueryWrapper query = activeLinks()
            .eq(LedgerWishLinkEntity::getWishId, wishId)
            .eq(LedgerWishLinkEntity::getIsPrimary, true);
        if (excludeId != null) {
            query.ne(LedgerWishLinkEntity::getId, excludeId);
        }
        LedgerWishLinkEntity clear = new LedgerWishLinkEntity();
        clear.setIsPrimary(false);
        mapper.updateByQuery(clear, true, query);
    }

    private LedgerWishEntity findAccessibleWish(Long wishId, Long operatorId) {
        QueryWrapper query = QueryWrapper.create()
            .eq(LedgerWishEntity::getIsDeleted, false)
            .eq(LedgerWishEntity::getId, wishId);
        dataScopeHelper.applyUserScope(query, operatorId, LedgerWishEntity::getUserId, LedgerWishEntity::getId);
        LedgerWishEntity wish = wishMapper.selectOneByQuery(query);
        if (wish == null) {
            throw new HpwtopException("关联心愿记录不存在", 404);
        }
        return wish;
    }

    private LedgerWishLinkEntity findLinkForAccess(Long id, Long operatorId) {
        QueryWrapper query = scopedLinks(operatorId).eq(LedgerWishLinkEntity::getId, id);
        LedgerWishLinkEntity entity = mapper.selectOneByQuery(query);
        if (entity == null) {
            throw new HpwtopException("商品链接记录不存在", 404);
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

    private QueryWrapper activeLinks() {
        return QueryWrapper.create().eq(LedgerWishLinkEntity::getIsDeleted, false);
    }

    private QueryWrapper scopedLinks(Long userId) {
        requireUser(userId);
        QueryWrapper query = activeLinks();
        dataScopeHelper.applyUserScope(
            query,
            userId,
            LedgerWishLinkEntity::getUserId,
            LedgerWishLinkEntity::getId);
        return query;
    }

    private QueryWrapper listQuery(Long operatorId, LedgerWishLinkQueryForm form) {
        requireUser(operatorId);
        boolean admin = isAdminUser();
        QueryWrapper query = scopedLinks(operatorId);

        if (form != null) {
            if (admin && form.getUserId() != null) {
                if (form.getUserId() <= 0) {
                    throw new HpwtopException("用户 ID 无效", 400);
                }
                query.eq(LedgerWishLinkEntity::getUserId, form.getUserId());
            }
            validateStatus(form.getStatus());

            query.eq(LedgerWishLinkEntity::getWishId, form.getWishId(), form.getWishId() != null)
                .eq(LedgerWishLinkEntity::getPlatformCode,
                    StringUtils.hasText(form.getPlatformCode()) ? form.getPlatformCode().strip() : null,
                    StringUtils.hasText(form.getPlatformCode()))
                .eq(LedgerWishLinkEntity::getIsPrimary, form.getIsPrimary(), form.getIsPrimary() != null)
                .eq(LedgerWishLinkEntity::getStatus, form.getStatus(), form.getStatus() != null);

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                query.and(w -> {
                    w.like(LedgerWishLinkEntity::getPlatformName, kw)
                        .or(LedgerWishLinkEntity::getProductTitle).like(kw)
                        .or(LedgerWishLinkEntity::getShopName).like(kw)
                        .or(LedgerWishLinkEntity::getSpecDesc).like(kw)
                        .or(LedgerWishLinkEntity::getRemark).like(kw);
                });
            }
        }
        applyOrder(query, form);
        return query;
    }

    private void applyOrder(QueryWrapper query, LedgerWishLinkQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "price" -> query.orderBy(LedgerWishLinkEntity::getPrice, asc);
                case "lowestPrice" -> query.orderBy(LedgerWishLinkEntity::getLowestPrice, asc);
                case "sortOrder" -> query.orderBy(LedgerWishLinkEntity::getSortOrder, asc);
                case "status" -> query.orderBy(LedgerWishLinkEntity::getStatus, asc);
                case "updatedAt" -> query.orderBy(LedgerWishLinkEntity::getUpdatedAt, asc);
                case "id" -> query.orderBy(LedgerWishLinkEntity::getId, asc);
                default -> query.orderBy(LedgerWishLinkEntity::getIsPrimary, false)
                    .orderBy(LedgerWishLinkEntity::getSortOrder, true)
                    .orderBy(LedgerWishLinkEntity::getPrice, true);
            }
            query.orderBy(LedgerWishLinkEntity::getId, true);
            return;
        }
        query.orderBy(LedgerWishLinkEntity::getIsPrimary, false)
            .orderBy(LedgerWishLinkEntity::getSortOrder, true)
            .orderBy(LedgerWishLinkEntity::getPrice, true)
            .orderBy(LedgerWishLinkEntity::getId, true);
    }

    private LedgerWishLinkEntity validatedChanges(LedgerWishLinkForm form, boolean creating) {
        LedgerWishLinkEntity changes = new LedgerWishLinkEntity();
        BeanUtils.copyProperties(form, changes);

        validateStatus(changes.getStatus());

        if (creating && !StringUtils.hasText(changes.getProductUrl())) {
            throw new HpwtopException("平台商品链接必填", 400);
        }
        if (changes.getProductUrl() != null) {
            String url = changes.getProductUrl().strip();
            if (url.isEmpty()) {
                throw new HpwtopException("平台商品链接不能为空", 400);
            }
            validateLength(url, 1000, "商品链接");
            changes.setProductUrl(url);
        }
        if (changes.getPlatformCode() != null) {
            String code = changes.getPlatformCode().strip();
            validateLength(code, 32, "平台编码");
            changes.setPlatformCode(code.isEmpty() ? "other" : code);
        }
        if (changes.getPlatformName() != null) {
            String name = changes.getPlatformName().strip();
            validateLength(name, 32, "平台展示名");
            changes.setPlatformName(name);
        }
        if (changes.getShareText() != null) {
            String text = changes.getShareText().strip();
            validateLength(text, 500, "分享口令");
            changes.setShareText(text);
        }
        if (changes.getProductTitle() != null) {
            String title = changes.getProductTitle().strip();
            validateLength(title, 200, "平台商品标题");
            changes.setProductTitle(title);
        }
        if (changes.getShopName() != null) {
            String shop = changes.getShopName().strip();
            validateLength(shop, 100, "店铺名称");
            changes.setShopName(shop);
        }
        if (changes.getSpecDesc() != null) {
            String spec = changes.getSpecDesc().strip();
            validateLength(spec, 128, "商品规格");
            changes.setSpecDesc(spec);
        }
        if (changes.getCurrencyCode() != null) {
            String currency = changes.getCurrencyCode().strip().toUpperCase(Locale.ROOT);
            validateLength(currency, 8, "币种代码");
            changes.setCurrencyCode(currency.isEmpty() ? "CNY" : currency);
        }
        if (changes.getPrice() != null) {
            validateAmount(changes.getPrice(), "当前到手价");
        }
        if (changes.getOriginalPrice() != null) {
            validateAmount(changes.getOriginalPrice(), "原价");
        }
        if (changes.getLowestPrice() != null) {
            validateAmount(changes.getLowestPrice(), "历史最低价");
        }
        if (changes.getRemark() != null) {
            String remark = changes.getRemark().strip();
            validateLength(remark, 255, "备注");
            changes.setRemark(remark);
        }
        return changes;
    }

    private void validateStatus(Integer status) {
        if (status != null && !STATUSES.contains(status)) {
            throw new HpwtopException("链接状态必须为 0 或 1", 400);
        }
    }

    private void validateAmount(BigDecimal amount, String fieldName) {
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new HpwtopException(fieldName + "不能小于 0", 400);
        }
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw new HpwtopException(fieldName + "超出允许范围", 400);
        }
    }

    private void validateLength(String value, int maxLen, String fieldName) {
        if (value.length() > maxLen) {
            throw new HpwtopException(fieldName + "长度不能超过 " + maxLen + " 个字符", 400);
        }
    }
}
