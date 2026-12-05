package com.hpwtop.core.security;

import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当前用户合并后的数据权限上下文
 * 1=全部数据，2=部门及子部门数据，3=本部门数据，4=本人数据，5=自定义部门数据
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataScopeContext implements Serializable {
    public static final int SCOPE_ALL = 1;
    public static final int SCOPE_DEPT_AND_CHILD = 2;
    public static final int SCOPE_DEPT_ONLY = 3;
    public static final int SCOPE_SELF_ONLY = 4;
    public static final int SCOPE_CUSTOM_DEPT = 5;

    /**
     * 是否拥有全部数据权限
     */
    private boolean all;

    /**
     * 允许访问的部门 ID 集合
     */
    @Builder.Default
    private Set<Long> departmentIds = new LinkedHashSet<>();

    /**
     * 允许访问的用户 ID 集合（由 departmentIds 解析的部门下属用户 + 本人）
     */
    @Builder.Default
    private Set<Long> userIds = new LinkedHashSet<>();

    /**
     * 是否包含本人数据
     */
    private boolean includeSelf;

    /**
     * 当前登录用户 ID
     */
    private Long currentUserId;

    public static DataScopeContext all(Long currentUserId) {
        return DataScopeContext.builder()
            .all(true)
            .includeSelf(true)
            .currentUserId(currentUserId)
            .departmentIds(new LinkedHashSet<>())
            .userIds(new LinkedHashSet<>())
            .build();
    }

    public static DataScopeContext selfOnly(Long currentUserId) {
        Set<Long> selfSet = new LinkedHashSet<>();
        if (currentUserId != null && currentUserId > 0) {
            selfSet.add(currentUserId);
        }
        return DataScopeContext.builder()
            .all(false)
            .includeSelf(true)
            .currentUserId(currentUserId)
            .departmentIds(new LinkedHashSet<>())
            .userIds(selfSet)
            .build();
    }

    public boolean canAccessUser(Long targetUserId) {
        if (all) {
            return true;
        }
        if (targetUserId == null) {
            return false;
        }
        if (includeSelf && targetUserId.equals(currentUserId)) {
            return true;
        }
        return userIds != null && userIds.contains(targetUserId);
    }

    public boolean canAccessDepartment(Long targetDeptId) {
        if (all) {
            return true;
        }
        if (targetDeptId == null) {
            return false;
        }
        return departmentIds != null && departmentIds.contains(targetDeptId);
    }

    public Set<Long> effectiveUserIds() {
        Set<Long> merged = new LinkedHashSet<>();
        if (userIds != null) {
            merged.addAll(userIds);
        }
        if (includeSelf && currentUserId != null && currentUserId > 0) {
            merged.add(currentUserId);
        }
        return Collections.unmodifiableSet(merged);
    }

    /**
     * 是否为跨用户管理视角（1=全部数据、2=部门及子部门、3=本部门、5=自定义部门）；
     * 返回 false 表示仅 4=本人数据。
     */
    public boolean isMultiUserScope() {
        return all || (departmentIds != null && !departmentIds.isEmpty());
    }
}
