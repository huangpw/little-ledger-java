package com.hpwtop.modules.ledger.service;

import java.util.Map;

/** 账本及成员管理服务。 */
public interface LedgerBookService {
    /** 查询当前用户的个人账本、已加入家庭账本及申请记录。 */
    Object books();

    /** 查询系统预设账本列表（供账户类型等表单下拉选择，默认包含个人账本）。 */
    Object presets();

    /** 账本管理分页列表。 */
    Object management(String keyword, String status, String role, int page, int size);

    /** 创建家庭账本。 */
    Object create(Map<String, Object> body);

    /** 查询账本成员列表。 */
    Object members(long book);

    /** 执行账本及成员操作（重命名、归档、删除、恢复、成员审批/增删改角色/转让等）。 */
    Object action(long book, String action, Map<String, Object> body, String ignoredKey);
}
