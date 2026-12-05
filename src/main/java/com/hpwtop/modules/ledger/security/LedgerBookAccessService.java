package com.hpwtop.modules.ledger.security;

import com.hpwtop.core.enums.LedgerBookTypeEnum;
import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** 个人账本校验归属，家庭账本直接通过base_sys_user成员关系授权。 */
@Service
@RequiredArgsConstructor
public class LedgerBookAccessService {
  private final JdbcTemplate jdbc;

  public long currentUser() {
    Long id = HpwtopSecurityUtil.getCurrentUserId();
    var type = HpwtopSecurityUtil.getCurrentUserType();
    if (id == null || id <= 0 || type == UserTypeEnum.UNKNOWN) throw new HpwtopException("请先登录", 401);
    String table = type == UserTypeEnum.ADMIN ? "base_sys_user" : "user_info";
    if (jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE id=? AND status=1", Integer.class, id) != 1)
      throw new HpwtopException("账号不存在或已停用", 401);
    return id;
  }

  /** 调用者事务内按用户串行，首次访问创建默认个人账本。 */
  public long ensurePersonal(long user) {
    String type = HpwtopSecurityUtil.getCurrentUserType().name();
    jdbc.queryForObject("SELECT pg_advisory_xact_lock(hashtext(?))", Object.class, "personal:" + type + ":" + user);
    var rows = jdbc.queryForList("SELECT id FROM ledger_book WHERE owner_id=? AND owner_type=? AND book_type='personal'", user, type);
    if (!rows.isEmpty()) return ((Number) rows.get(0).get("id")).longValue();
    var presets = jdbc.queryForList(
        "SELECT id, name, short_name, COALESCE(NULLIF(currency_code, ''), 'CNY') AS currency_code "
            + "FROM ledger_book WHERE COALESCE(is_system, FALSE) = TRUE "
            + "ORDER BY CASE WHEN book_type = 'personal' THEN 0 ELSE 1 END, id ASC LIMIT 1");
    Long presetBookId = (!presets.isEmpty() && presets.get(0).get("id") instanceof Number num) ? num.longValue() : null;
    String bookName = (!presets.isEmpty() && !Objects.toString(presets.get(0).get("name"), "").isBlank())
        ? Objects.toString(presets.get(0).get("name"), "").trim() : "个人账本";
    String shortName = (!presets.isEmpty() && !Objects.toString(presets.get(0).get("short_name"), "").isBlank())
        ? Objects.toString(presets.get(0).get("short_name"), "").trim() : deriveShortName(bookName);
    String currencyCode = (!presets.isEmpty() && !Objects.toString(presets.get(0).get("currency_code"), "").isBlank())
        ? Objects.toString(presets.get(0).get("currency_code"), "").trim() : "CNY";
    long book = jdbc.queryForObject(
        "INSERT INTO ledger_book(name,short_name,owner_id,owner_type,book_type,currency_code,is_system,system_preset_id) VALUES(?,?,?,?,'personal',?,false,?) RETURNING id",
        Long.class, bookName, shortName, user, type, currencyCode, presetBookId);
    copySystemCategoriesTree(book, user, type);
    return book;
  }

  private String deriveShortName(String bookName) {
    StringBuilder zh = new StringBuilder(2);
    if (bookName != null) {
      for (int i = 0; i < bookName.length() && zh.length() < 2; i++) {
        char c = bookName.charAt(i);
        if (c >= '\u4e00' && c <= '\u9fa5') zh.append(c);
      }
    }
    if (!zh.isEmpty()) return zh.toString();
    String trimmed = bookName == null ? "" : bookName.strip();
    return trimmed.length() <= 2 ? trimmed : trimmed.substring(0, 2);
  }

  /** 按层级完整复制系统预设收支分类树，保持 parent_id/ancestors/level/node_type 树形结构不扁平化。 */
  private void copySystemCategoriesTree(long bookId, long userId, String userType) {
    var templates = jdbc.queryForList(
        "SELECT id, parent_id, level, node_type, direction, category_code, category_name, "
            + "badge_text, keywords, icon, icon_type, icon_color, icon_bg_color, "
            + "monthly_budget, over_budget_alert, include_in_total, is_pinned, is_fixed, "
            + "is_selectable, sort_order, status, remark "
            + "FROM ledger_category "
            + "WHERE ledger_id = 0 AND user_id = 0 AND is_system = TRUE AND is_deleted = FALSE "
            + "ORDER BY level ASC, direction ASC, parent_id ASC, sort_order ASC, id ASC");
    Map<Long, Long> oldToNewId = new HashMap<>(templates.size() * 2);
    Map<Long, String> newIdToAncestors = new HashMap<>(templates.size() * 2);
    Map<Long, Integer> newIdToLevel = new HashMap<>(templates.size() * 2);
    for (var tpl : templates) {
      long oldId = ((Number) tpl.get("id")).longValue();
      long oldParentId = tpl.get("parent_id") instanceof Number n ? n.longValue() : 0L;
      long newParentId = 0L;
      String ancestors = "0";
      int level = 1;
      if (oldParentId > 0 && oldToNewId.containsKey(oldParentId)) {
        newParentId = oldToNewId.get(oldParentId);
        ancestors = newIdToAncestors.get(newParentId) + "," + newParentId;
        level = newIdToLevel.get(newParentId) + 1;
      }
      Long newId = jdbc.queryForObject(
          "INSERT INTO ledger_category("
              + "ledger_id, user_id, user_type, parent_id, ancestors, level, node_type, direction, "
              + "category_code, category_name, badge_text, keywords, icon, icon_type, icon_color, icon_bg_color, "
              + "monthly_budget, over_budget_alert, include_in_total, is_pinned, is_fixed, is_selectable, "
              + "sort_order, is_system, system_preset_id, status, remark, is_deleted, created_by, updated_by"
              + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,FALSE,?,?,?,FALSE,?,?) RETURNING id",
          Long.class,
          bookId, userId, userType, newParentId, ancestors, level, tpl.get("node_type"), tpl.get("direction"),
          tpl.get("category_code"), tpl.get("category_name"), tpl.get("badge_text"), tpl.get("keywords"),
          tpl.get("icon"), tpl.get("icon_type"), tpl.get("icon_color"), tpl.get("icon_bg_color"),
          tpl.get("monthly_budget"), tpl.get("over_budget_alert"), tpl.get("include_in_total"),
          tpl.get("is_pinned"), tpl.get("is_fixed"), tpl.get("is_selectable"),
          tpl.get("sort_order"), oldId, tpl.get("status"), tpl.get("remark"), userId, userId);
      if (newId != null) {
        oldToNewId.put(oldId, newId);
        newIdToAncestors.put(newId, ancestors);
        newIdToLevel.put(newId, level);
      }
    }
  }

  public LedgerBookScope.Scope resolve(Long requested, boolean write) {
    long user = currentUser();
    if (requested != null && requested < 0) throw new HpwtopException("账本ID无效",400);
    long id = requested == null || requested == 0 ? ensurePersonal(user) : requested;
    var rows = jdbc.queryForList("SELECT * FROM ledger_book WHERE id=?", id);
    if (rows.isEmpty()) throw new HpwtopException("账本不存在",404);
    var book = rows.get(0);
    var type = LedgerBookTypeEnum.fromCode((String)book.get("book_type"));
    String role;
    if (type == LedgerBookTypeEnum.PERSONAL) {
      if (!Objects.equals(book.get("owner_id"),user) || !Objects.equals(book.get("owner_type"),HpwtopSecurityUtil.getCurrentUserType().name()))
        throw new HpwtopException("无权访问该个人账本",403);
      role="owner";
    } else {
      if (HpwtopSecurityUtil.getCurrentUserType()!=UserTypeEnum.ADMIN) throw new HpwtopException("请使用系统用户访问家庭账本",403);
      var members=jdbc.queryForList("SELECT role FROM ledger_family_member WHERE ledger_id=? AND user_id=? AND status='active' AND approval_status='approved'",id,user);
      if(members.isEmpty()) throw new HpwtopException("你不是该账本的有效成员",403);
      role=(String)members.get(0).get("role");
    }
    String status=(String)book.get("status");
    if(write && (!status.equals("active") || role.equals("viewer"))) throw new HpwtopException("账本只读或没有写入权限",403);
    return new LedgerBookScope.Scope(id,user,HpwtopSecurityUtil.getCurrentUserType().name(),type,role,status);
  }
}
