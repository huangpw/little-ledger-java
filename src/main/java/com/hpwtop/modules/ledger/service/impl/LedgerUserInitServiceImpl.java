package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.modules.ledger.mapper.LedgerAccountTypeMapper;
import com.hpwtop.modules.ledger.mapper.LedgerCategoryMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountTypeEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerCategoryEntity;
import com.hpwtop.modules.ledger.service.LedgerUserInitService;
import com.mybatisflex.core.query.QueryWrapper;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 新用户及账本基础数据初始化公共服务实现
 * - 个人账本：每人先复制一份系统预设账本，再按该个人账本 ledger_id 复制一份账户类型树与收支分类树
 * - 家庭账本：创建家庭账本时按家庭账本 ledger_id 初始化唯一一份公共账户类型树与收支分类树
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LedgerUserInitServiceImpl implements LedgerUserInitService {
    private static final long ROOT_ID = 0L;
    private static final long SYSTEM_USER_ID = 0L;
    private static final long SYSTEM_LEDGER_ID = 0L;

    private final JdbcTemplate jdbc;
    private final LedgerAccountTypeMapper accountTypeMapper;
    private final LedgerCategoryMapper categoryMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void initDefaultLedgerDataForNewUser(Long targetUserId, Long operatorId) {
        if (targetUserId == null || targetUserId <= SYSTEM_USER_ID) {
            throw new HpwtopException("目标用户 ID 无效", 400);
        }
        Long effectiveOperator = (operatorId != null && operatorId > 0) ? operatorId : targetUserId;

        // 1. 先将账本管理的系统预设数据复制一份给新用户（个人账本，每人一份）
        Long personalLedgerId = copySystemBookToUser(targetUserId);

        // 2. 再为该个人账本复制系统预设账户类型与收支分类树（写入 user_id + ledger_id，is_system = false）
        initDefaultLedgerDataForBook(personalLedgerId, targetUserId, effectiveOperator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long copySystemBookToUser(Long targetUserId) {
        if (targetUserId == null || targetUserId <= SYSTEM_USER_ID) {
            throw new HpwtopException("目标用户 ID 无效", 400);
        }

        // 幂等检查：若该用户已有个人账本，直接复用（每人仅有一份个人账本）
        List<Long> existingPersonal = jdbc.queryForList(
            "SELECT id FROM ledger_book WHERE owner_id = ? AND book_type = 'personal' ORDER BY id ASC LIMIT 1",
            Long.class,
            targetUserId
        );
        if (!existingPersonal.isEmpty() && existingPersonal.get(0) != null) {
            return existingPersonal.get(0);
        }

        // 读取账本管理中的系统预设账本（优先取 personal 预设，其次取任意 is_system = true 预设）
        List<Map<String, Object>> presets = jdbc.queryForList(
            "SELECT id, name, short_name, COALESCE(NULLIF(currency_code, ''), 'CNY') AS currency_code "
                + "FROM ledger_book "
                + "WHERE COALESCE(is_system, FALSE) = TRUE "
                + "ORDER BY CASE WHEN book_type = 'personal' THEN 0 ELSE 1 END, id ASC LIMIT 1"
        );

        Long systemPresetId = null;
        String bookName = "个人账本";
        String shortName = "个人";
        String currencyCode = "CNY";
        if (!presets.isEmpty()) {
            Map<String, Object> tpl = presets.get(0);
            Object tplId = tpl.get("id");
            if (tplId instanceof Number num) {
                systemPresetId = num.longValue();
            }
            String tplName = Objects.toString(tpl.get("name"), "").trim();
            if (!tplName.isEmpty()) {
                bookName = tplName;
            }
            String tplShortName = Objects.toString(tpl.get("short_name"), "").trim();
            if (!tplShortName.isEmpty()) {
                shortName = tplShortName;
            } else {
                StringBuilder zh = new StringBuilder(2);
                for (int i = 0; i < bookName.length() && zh.length() < 2; i++) {
                    char c = bookName.charAt(i);
                    if (c >= '\u4e00' && c <= '\u9fa5') zh.append(c);
                }
                shortName = !zh.isEmpty() ? zh.toString() : (bookName.length() <= 2 ? bookName : bookName.substring(0, 2));
            }
            String tplCurrency = Objects.toString(tpl.get("currency_code"), "").trim();
            if (!tplCurrency.isEmpty()) {
                currencyCode = tplCurrency;
            }
        }

        Long newBookId = jdbc.queryForObject(
            "INSERT INTO ledger_book (name, short_name, owner_id, owner_type, book_type, currency_code, is_system, system_preset_id) "
                + "VALUES (?, ?, ?, 'ADMIN', 'personal', ?, FALSE, ?) RETURNING id",
            Long.class,
            bookName,
            shortName,
            targetUserId,
            currencyCode,
            systemPresetId
        );
        log.info("已为用户(userId={})复制系统预设账本 -> ledgerId={}, systemPresetId={}, name={}, shortName={}",
            targetUserId, newBookId, systemPresetId, bookName, shortName);
        return newBookId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void initDefaultLedgerDataForBook(Long ledgerId, Long ownerUserId, Long operatorId) {
        if (ledgerId == null || ledgerId <= SYSTEM_LEDGER_ID) {
            throw new HpwtopException("目标账本 ID 无效", 400);
        }
        if (ownerUserId == null || ownerUserId <= SYSTEM_USER_ID) {
            throw new HpwtopException("归属用户 ID 无效", 400);
        }
        Long effectiveOperator = (operatorId != null && operatorId > 0) ? operatorId : ownerUserId;
        int copiedAccountTypes = copySystemAccountTypesToBook(ledgerId, ownerUserId, effectiveOperator);
        int copiedCategories = copySystemCategoriesToBook(ledgerId, ownerUserId, effectiveOperator);
        log.info("初始化账本(ledgerId={}, ownerUserId={})默认基础数据完成：账户类型 {} 条，收支分类 {} 条",
            ledgerId, ownerUserId, copiedAccountTypes, copiedCategories);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int copySystemAccountTypesToBook(Long ledgerId, Long ownerUserId, Long operatorId) {
        if (ledgerId == null || ledgerId <= SYSTEM_LEDGER_ID) {
            throw new HpwtopException("目标账本 ID 无效", 400);
        }
        if (ownerUserId == null || ownerUserId <= SYSTEM_USER_ID) {
            throw new HpwtopException("归属用户 ID 无效", 400);
        }
        accountTypeMapper.lockForTreeWrite();

        // 幂等保护：按 ledger_id 检查，确保每个个人账本/家庭账本仅有一份数据
        long existingCount = accountTypeMapper.selectCountByQuery(QueryWrapper.create()
            .eq(LedgerAccountTypeEntity::getLedgerId, ledgerId)
            .eq(LedgerAccountTypeEntity::getIsDeleted, false));
        if (existingCount > 0) {
            return 0;
        }

        // 按层级升序查询系统预设模板（user_id = 0, ledger_id = 0, is_system = true），确保父节点先于子节点插入
        List<LedgerAccountTypeEntity> templates = accountTypeMapper.selectListByQuery(QueryWrapper.create()
            .eq(LedgerAccountTypeEntity::getUserId, SYSTEM_USER_ID)
            .eq(LedgerAccountTypeEntity::getLedgerId, SYSTEM_LEDGER_ID)
            .eq(LedgerAccountTypeEntity::getIsSystem, true)
            .eq(LedgerAccountTypeEntity::getIsDeleted, false)
            .orderBy(LedgerAccountTypeEntity::getLevel, true)
            .orderBy(LedgerAccountTypeEntity::getParentId, true)
            .orderBy(LedgerAccountTypeEntity::getSortOrder, true)
            .orderBy(LedgerAccountTypeEntity::getId, true));
        if (templates.isEmpty()) {
            return 0;
        }

        Long effectiveOperator = (operatorId != null && operatorId > 0) ? operatorId : ownerUserId;
        Map<Long, LedgerAccountTypeEntity> oldIdToNewNode = new HashMap<>(templates.size() * 2);
        int count = 0;
        for (LedgerAccountTypeEntity tpl : templates) {
            LedgerAccountTypeEntity copy = new LedgerAccountTypeEntity();
            BeanUtils.copyProperties(tpl, copy, "id", "systemPresetId", "createdAt", "updatedAt", "children");
            copy.setId(null);
            copy.setUserId(ownerUserId);
            copy.setLedgerId(ledgerId);
            copy.setIsSystem(false);
            copy.setSystemPresetId(tpl.getId());
            copy.setIsDeleted(false);
            copy.setCreatedBy(effectiveOperator);
            copy.setUpdatedBy(effectiveOperator);

            Long oldParentId = tpl.getParentId() == null ? ROOT_ID : tpl.getParentId();
            if (oldParentId == ROOT_ID) {
                copy.setParentId(ROOT_ID);
                copy.setAncestors("0");
                copy.setLevel(1);
            } else {
                LedgerAccountTypeEntity newParent = oldIdToNewNode.get(oldParentId);
                if (newParent != null) {
                    copy.setParentId(newParent.getId());
                    copy.setAncestors(newParent.getAncestors() + "," + newParent.getId());
                    copy.setLevel(newParent.getLevel() + 1);
                } else {
                    copy.setParentId(ROOT_ID);
                    copy.setAncestors("0");
                    copy.setLevel(1);
                }
            }

            accountTypeMapper.insertSelective(copy);
            oldIdToNewNode.put(tpl.getId(), copy);
            count++;
        }
        return count;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int copySystemCategoriesToBook(Long ledgerId, Long ownerUserId, Long operatorId) {
        if (ledgerId == null || ledgerId <= SYSTEM_LEDGER_ID) {
            throw new HpwtopException("目标账本 ID 无效", 400);
        }
        if (ownerUserId == null || ownerUserId <= SYSTEM_USER_ID) {
            throw new HpwtopException("归属用户 ID 无效", 400);
        }
        categoryMapper.lockForTreeWrite();

        // 幂等保护：按 ledger_id 检查，确保每个个人账本/家庭账本仅有一份数据
        long existingCount = categoryMapper.selectCountByQuery(QueryWrapper.create()
            .eq(LedgerCategoryEntity::getLedgerId, ledgerId)
            .eq(LedgerCategoryEntity::getIsDeleted, false));
        if (existingCount > 0) {
            return 0;
        }

        // 按层级升序查询系统预设模板（user_id = 0, ledger_id = 0, is_system = true），确保父节点先于子节点插入
        List<LedgerCategoryEntity> templates = categoryMapper.selectListByQuery(QueryWrapper.create()
            .eq(LedgerCategoryEntity::getUserId, SYSTEM_USER_ID)
            .eq(LedgerCategoryEntity::getLedgerId, SYSTEM_LEDGER_ID)
            .eq(LedgerCategoryEntity::getIsSystem, true)
            .eq(LedgerCategoryEntity::getIsDeleted, false)
            .orderBy(LedgerCategoryEntity::getLevel, true)
            .orderBy(LedgerCategoryEntity::getDirection, true)
            .orderBy(LedgerCategoryEntity::getParentId, true)
            .orderBy(LedgerCategoryEntity::getSortOrder, true)
            .orderBy(LedgerCategoryEntity::getId, true));
        if (templates.isEmpty()) {
            return 0;
        }

        Long effectiveOperator = (operatorId != null && operatorId > 0) ? operatorId : ownerUserId;
        Map<Long, LedgerCategoryEntity> oldIdToNewNode = new HashMap<>(templates.size() * 2);
        int count = 0;
        for (LedgerCategoryEntity tpl : templates) {
            LedgerCategoryEntity copy = new LedgerCategoryEntity();
            BeanUtils.copyProperties(tpl, copy, "id", "systemPresetId", "createdAt", "updatedAt", "children");
            copy.setId(null);
            copy.setUserId(ownerUserId);
            copy.setLedgerId(ledgerId);
            copy.setIsSystem(false);
            copy.setSystemPresetId(tpl.getId());
            copy.setIsDeleted(false);
            copy.setCreatedBy(effectiveOperator);
            copy.setUpdatedBy(effectiveOperator);

            Long oldParentId = tpl.getParentId() == null ? ROOT_ID : tpl.getParentId();
            if (oldParentId == ROOT_ID) {
                copy.setParentId(ROOT_ID);
                copy.setAncestors("0");
                copy.setLevel(1);
            } else {
                LedgerCategoryEntity newParent = oldIdToNewNode.get(oldParentId);
                if (newParent != null) {
                    copy.setParentId(newParent.getId());
                    copy.setAncestors(newParent.getAncestors() + "," + newParent.getId());
                    copy.setLevel(newParent.getLevel() + 1);
                } else {
                    copy.setParentId(ROOT_ID);
                    copy.setAncestors("0");
                    copy.setLevel(1);
                }
            }

            categoryMapper.insertSelective(copy);
            oldIdToNewNode.put(tpl.getId(), copy);
            count++;
        }
        return count;
    }
}
