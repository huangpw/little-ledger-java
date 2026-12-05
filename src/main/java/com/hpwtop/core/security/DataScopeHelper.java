package com.hpwtop.core.security;

import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.base.service.sys.BaseSysPermsService;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.LambdaGetter;
import java.util.LinkedHashSet;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 统一数据权限过滤助手（方案 A：通过 user_id 关联部门用户实现零改表数据权限隔离）
 */
@Component
@RequiredArgsConstructor
public class DataScopeHelper {
    private final BaseSysPermsService baseSysPermsService;

    /**
     * 获取当前登录用户的数据权限上下文
     * - 后台管理员：按其所分配角色的 data_scope 合并计算
     * - App 普通用户：严格隔离为仅本人数据
     */
    public DataScopeContext currentScope() {
        return currentScope(null);
    }

    /**
     * 获取数据权限上下文，非后台用户或未注入 SecurityContext 时回退为 fallbackUserId 本人数据
     */
    public DataScopeContext currentScope(Long fallbackUserId) {
        if (HpwtopSecurityUtil.getCurrentUserType() == UserTypeEnum.ADMIN) {
            return baseSysPermsService.getCurrentDataScope();
        }
        Long effectiveUserId = (fallbackUserId != null && fallbackUserId > 0)
            ? fallbackUserId
            : HpwtopSecurityUtil.getCurrentUserId();
        return DataScopeContext.selfOnly(effectiveUserId);
    }

    /**
     * 对包含 user_id 的业务查询施加数据权限过滤
     */
    public <T> void applyUserScope(
        QueryWrapper query,
        LambdaGetter<T> userIdGetter,
        LambdaGetter<T> idGetter
    ) {
        applyUserScope(query, null, userIdGetter, idGetter);
    }

    /**
     * 对包含 user_id 的业务查询施加数据权限过滤（支持传入当前操作人 ID 作为非后台场景回退）
     */
    public <T> void applyUserScope(
        QueryWrapper query,
        Long fallbackUserId,
        LambdaGetter<T> userIdGetter,
        LambdaGetter<T> idGetter
    ) {
        var book = com.hpwtop.modules.ledger.security.LedgerBookScope.current();
        if (book != null) {
            if (book.personal()) query.eq(userIdGetter, book.sourceUserId());
            return;
        }
        DataScopeContext scope = currentScope(fallbackUserId);
        if (scope.isAll()) {
            return;
        }
        Set<Long> allowedUserIds = scope.effectiveUserIds();
        if (allowedUserIds.isEmpty()) {
            query.eq(idGetter, -1L);
            return;
        }
        if (allowedUserIds.size() == 1) {
            query.eq(userIdGetter, allowedUserIds.iterator().next());
        } else {
            query.in(userIdGetter, allowedUserIds);
        }
    }

    /**
     * 对同时包含系统预设数据（如 user_id = 0）和用户私有数据的业务查询施加数据权限过滤
     */
    public <T> void applyUserScopeIncludingSystem(
        QueryWrapper query,
        Long fallbackUserId,
        LambdaGetter<T> userIdGetter,
        Long systemUserId
    ) {
        var book = com.hpwtop.modules.ledger.security.LedgerBookScope.current();
        if (book != null) {
            if (book.personal()) query.in(userIdGetter, java.util.List.of(book.sourceUserId(),systemUserId));
            return;
        }
        DataScopeContext scope = currentScope(fallbackUserId);
        if (scope.isAll()) {
            return;
        }
        Set<Long> allowed = new LinkedHashSet<>(scope.effectiveUserIds());
        if (systemUserId != null) {
            allowed.add(systemUserId);
        }
        if (allowed.size() == 1) {
            query.eq(userIdGetter, allowed.iterator().next());
        } else {
            query.in(userIdGetter, allowed);
        }
    }

    /**
     * 校验当前用户是否有权访问指定归属用户的数据（用于 info / update / delete 防水平越权）
     */
    public boolean canAccessUser(Long targetUserId) {
        return currentScope().canAccessUser(targetUserId);
    }

    /**
     * 校验当前用户是否有权访问指定归属用户的数据（支持非后台场景回退）
     */
    public boolean canAccessUser(Long fallbackUserId, Long targetUserId) {
        var book = com.hpwtop.modules.ledger.security.LedgerBookScope.current();
        if(book!=null)return !book.personal() || java.util.Objects.equals(book.sourceUserId(),targetUserId);
        return currentScope(fallbackUserId).canAccessUser(targetUserId);
    }

    /**
     * 断言当前用户有权操作指定归属用户的数据，无权时抛出 403
     */
    public void assertCanAccessUser(Long fallbackUserId, Long targetUserId) {
        if (!canAccessUser(fallbackUserId, targetUserId)) {
            throw new HpwtopException("无权操作该用户的数据", 403);
        }
    }

    /**
     * 当前用户是否拥有全部数据权限
     */
    public boolean isAllDataScope() {
        if(com.hpwtop.modules.ledger.security.LedgerBookScope.current()!=null)return false;
        return currentScope().isAll();
    }
}
