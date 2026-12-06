package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.modules.base.entity.sys.BaseSysUserEntity;
import com.hpwtop.modules.base.mapper.sys.BaseSysUserMapper;
import com.hpwtop.modules.user.entity.UserInfoEntity;
import com.hpwtop.modules.user.mapper.UserInfoMapper;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.StringUtils;

final class LedgerBookLookup {
    private LedgerBookLookup() {
    }

    static Map<Long, String> resolveShortNames(JdbcTemplate jdbcTemplate, Set<Long> ledgerIds) {
        Map<Long, String> result = new HashMap<>();
        if (ledgerIds == null || ledgerIds.isEmpty() || jdbcTemplate == null) {
            return result;
        }
        String placeholders = String.join(",", Collections.nCopies(ledgerIds.size(), "?"));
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

    static Map<Long, String> resolveUserNames(
        BaseSysUserMapper sysUserMapper,
        UserInfoMapper userInfoMapper,
        Set<Long> userIds
    ) {
        Map<Long, String> result = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return result;
        }
        if (sysUserMapper != null) {
            for (BaseSysUserEntity user : sysUserMapper.selectListByIds(userIds)) {
                String displayName = firstNonBlank(user.getName(), user.getNickName(), user.getUsername());
                if (displayName != null) {
                    result.put(user.getId(), displayName);
                }
            }
        }
        Set<Long> remaining = new HashSet<>(userIds);
        remaining.removeAll(result.keySet());
        if (!remaining.isEmpty() && userInfoMapper != null) {
            for (UserInfoEntity appUser : userInfoMapper.selectListByIds(remaining)) {
                String displayName = firstNonBlank(appUser.getNickName(), appUser.getPhone());
                if (displayName != null) {
                    result.put(appUser.getId(), displayName);
                }
            }
        }
        return result;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.strip();
            }
        }
        return null;
    }
}
