package com.hpwtop.modules.ledger.service;

/**
 * 新用户及账本基础数据初始化公共服务
 * 规则：
 *   1. 每位新用户拥有 1 份个人账本（从系统预设账本复制）及对应的 1 份个人账户类型树、收支分类树（带 ledger_id）
 *   2. 每个家庭账本仅拥有 1 份公共账户类型树与收支分类树（按 ledger_id 幂等隔离，全员共享）
 */
public interface LedgerUserInitService {

    /**
     * 新用户注册/新增后的一站式初始化：
     * 1) 先复制系统预设账本给新用户（生成其个人账本，返回 personalLedgerId）
     * 2) 再将系统预设账户类型（ledger_account_type）与收支分类（ledger_category）树复制一份，
     *    绑定 user_id = targetUserId、ledger_id = personalLedgerId、is_system = false
     *
     * @param targetUserId 新用户 ID（base_sys_user.id）
     * @param operatorId   操作人 ID
     */
    void initDefaultLedgerDataForNewUser(Long targetUserId, Long operatorId);

    /**
     * 将账本管理中系统预设（is_system = true）的账本复制一份给目标用户作为个人账本（幂等，每人一份）。
     *
     * @param targetUserId 目标用户 ID
     * @return 该用户的个人账本 ID（ledger_book.id）
     */
    Long copySystemBookToUser(Long targetUserId);

    /**
     * 为指定账本（个人账本或家庭账本）初始化唯一一份账户类型树与收支分类树（按 ledger_id 幂等）。
     *
     * @param ledgerId    目标账本 ID（ledger_book.id）
     * @param ownerUserId 归属用户 ID（个人账本为本人 ID，家庭账本为创建者 ID）
     * @param operatorId  操作人 ID
     */
    void initDefaultLedgerDataForBook(Long ledgerId, Long ownerUserId, Long operatorId);

    /**
     * 为指定账本复制系统预设账户类型树（按 ledger_id 幂等，is_system = false）
     */
    int copySystemAccountTypesToBook(Long ledgerId, Long ownerUserId, Long operatorId);

    /**
     * 为指定账本复制系统预设收支分类树（按 ledger_id 幂等，is_system = false）
     */
    int copySystemCategoriesToBook(Long ledgerId, Long ownerUserId, Long operatorId);
}
