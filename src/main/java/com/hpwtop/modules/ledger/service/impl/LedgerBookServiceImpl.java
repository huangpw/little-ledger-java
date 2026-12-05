package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.security.LedgerBookAccessService;
import com.hpwtop.modules.ledger.security.LedgerBookScope;
import com.hpwtop.modules.ledger.service.LedgerBookService;
import com.hpwtop.modules.ledger.service.LedgerUserInitService;
import java.util.*;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** 账本及成员管理实现。财务数据全部由原业务接口按ledger_id处理。 */
@Service
@RequiredArgsConstructor
public class LedgerBookServiceImpl implements LedgerBookService {
  private final JdbcTemplate jdbc;
  private final LedgerUserInitService ledgerUserInitService;
  private final DataScopeHelper dataScopeHelper;

  private <T> T transaction(Supplier<T> task) {
    return new TransactionTemplate(new DataSourceTransactionManager(Objects.requireNonNull(jdbc.getDataSource())))
        .execute(status -> task.get());
  }

  private LedgerBookAccessService access() { return new LedgerBookAccessService(jdbc); }
  private void fail(String message) { throw new HpwtopException(message, 400); }

  private long id(Map<String, Object> body, String key) {
    try { long id = Long.parseLong(String.valueOf(body.get(key))); if (id > 0) return id; } catch (Exception ignored) {}
    throw new HpwtopException("无效的" + key, 400);
  }

  private String name(Map<String, Object> body) {
    String name = Objects.toString(body.get("name"), "").strip();
    if (name.isEmpty() || name.length() > 64) fail("账本名称须为1至64个字符");
    return name;
  }

  private String shortName(Map<String, Object> body, String bookName) {
    String sn = Objects.toString(body.get("shortName"), "").strip();
    if (sn.length() > 16) fail("账本中文简称不能超过16个字符");
    if (!sn.isEmpty()) return sn;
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

  private void manager(LedgerBookScope.Scope scope) {
    if (!Set.of("owner", "admin").contains(scope.role())) throw new HpwtopException("需要账本管理权限", 403);
  }

  @Override
  public Object books() {
    return transaction(() -> {
      long user = access().currentUser(); long personal = access().ensurePersonal(user);
      boolean isAdmin = isAdminRole(user);
      boolean isAllDataScope = isAllDataScope();
      var mine = jdbc.queryForMap(
          "SELECT b.*,'owner' AS role,"
              + "(SELECT coalesce(nullif(u.nick_name,''),u.name,u.username) FROM base_sys_user u WHERE u.id=b.owner_id) AS owner_name,"
              + "(SELECT count(*) FROM ledger_family_member x WHERE x.ledger_id=b.id AND x.status='active' AND x.approval_status='approved') AS member_count,"
              + "(SELECT count(*) FROM ledger_account a WHERE a.ledger_id=b.id AND NOT a.is_deleted) AS account_count,"
              + "(SELECT count(*) FROM ledger_record r WHERE r.ledger_id=b.id AND NOT r.is_deleted) AS record_count,"
              + "(SELECT coalesce(sum(current_balance),0) FROM ledger_account a WHERE a.ledger_id=b.id AND NOT a.is_deleted) AS net_assets "
              + "FROM ledger_book b WHERE b.id=?",
          personal);
      var family = HpwtopSecurityUtil.getCurrentUserType() == UserTypeEnum.ADMIN
          ? jdbc.queryForList("SELECT b.*,m.role FROM ledger_book b JOIN ledger_family_member m ON m.ledger_id=b.id WHERE m.user_id=? AND m.status='active' AND m.approval_status='approved' AND b.book_type='family' AND b.status<>'deleted' ORDER BY b.updated_at DESC", user)
          : List.of();
      var applications = HpwtopSecurityUtil.getCurrentUserType() == UserTypeEnum.ADMIN
          ? jdbc.queryForList("SELECT b.id,b.name,m.approval_status FROM ledger_book b JOIN ledger_family_member m ON m.ledger_id=b.id WHERE m.user_id=? AND m.status='active' AND m.approval_status<>'approved'", user)
          : List.of();
      Map<String, Object> res = new LinkedHashMap<>();
      res.put("personal", mine);
      res.put("books", family.isEmpty() ? List.of(mine) : family);
      res.put("applications", applications);
      res.put("actorId", user);
      res.put("isAdmin", isAdmin);
      res.put("isAllDataScope", isAllDataScope);
      return res;
    });
  }

  @Override
  public Object presets() {
    return transaction(() -> {
      access().currentUser();
      return jdbc.queryForList(
          "SELECT id, name, short_name, book_type, is_system FROM ledger_book "
              + "WHERE status = 'active' AND (COALESCE(is_system, false) = true OR id = 1) "
              + "ORDER BY CASE WHEN book_type = 'personal' THEN 0 ELSE 1 END, id ASC");
    });
  }

  private boolean isAllDataScope() {
    return HpwtopSecurityUtil.isSuperAdmin() || dataScopeHelper.currentScope().isAll();
  }

  private boolean isAdminRole(long userId) {
    if (HpwtopSecurityUtil.isSuperAdmin()) return true;
    Integer nonGuestRoles = jdbc.queryForObject("SELECT count(*) FROM base_sys_user_role WHERE user_id=? AND role_id<>2", Integer.class, userId);
    return nonGuestRoles != null && nonGuestRoles > 0;
  }

  @Override
  public Object management(String keyword, String status, String role, int page, int size) {
    return transaction(() -> {
      long user = access().currentUser();
      if (page < 1 || size < 1 || size > 100 || keyword.length() > 64 || !Set.of("all", "active", "archived", "deleted").contains(status) || !Set.of("all", "owner", "admin", "editor", "viewer").contains(role)) fail("查询条件无效");
      if (HpwtopSecurityUtil.getCurrentUserType() != UserTypeEnum.ADMIN) return Map.of("list", List.of(), "total", 0, "summary", Map.of(), "actorId", user);
      long personalId = access().ensurePersonal(user);
      var dataScope = dataScopeHelper.currentScope();
      boolean allScope = HpwtopSecurityUtil.isSuperAdmin() || dataScope.isAll();
      // 暂先注释 2=部门及子部门数据、3=本部门数据、5=自定义部门数据，仅保留 1=全部数据 与 4=本人数据
      // boolean deptScope = !allScope && dataScope.isMultiUserScope();
      String from;
      List<Object> args = new ArrayList<>();
      args.add(user);
      if (allScope) {
        from = " FROM ledger_book b LEFT JOIN ledger_family_member m ON m.ledger_id=b.id AND m.user_id=? AND m.status='active' AND m.approval_status='approved' WHERE 1=1";
      /*
      } else if (deptScope) {
        Set<Long> allowedUsers = dataScope.effectiveUserIds();
        String placeholders = String.join(",", Collections.nCopies(Math.max(allowedUsers.size(), 1), "?"));
        from = " FROM ledger_book b LEFT JOIN ledger_family_member m ON m.ledger_id=b.id AND m.user_id=? AND m.status='active' AND m.approval_status='approved' WHERE (b.owner_id IN (" + placeholders + ") OR m.id IS NOT NULL)";
        if (allowedUsers.isEmpty()) {
          args.add(-1L);
        } else {
          args.addAll(allowedUsers);
        }
      */
      } else {
        from = " FROM ledger_book b LEFT JOIN ledger_family_member m ON m.ledger_id=b.id AND m.user_id=? AND m.status='active' AND m.approval_status='approved' WHERE (b.id=? OR (b.owner_id=? AND COALESCE(UPPER(b.owner_type),'ADMIN')='ADMIN' AND COALESCE(b.is_system,false)=false) OR m.id IS NOT NULL)";
        args.add(personalId);
        args.add(user);
      }
      if (!keyword.isBlank()) { from += " AND (position(lower(?) in lower(b.name))>0 OR position(lower(?) in lower(coalesce(b.short_name,'')))>0)"; args.add(keyword.strip()); args.add(keyword.strip()); }
      if (!status.equals("all")) { from += " AND b.status=?"; args.add(status); }
      if (!role.equals("all")) { from += " AND coalesce(m.role, CASE WHEN b.owner_id=? THEN 'owner' ELSE '' END)=?"; args.add(user); args.add(role); }
      long total = jdbc.queryForObject("SELECT count(*)" + from, Long.class, args.toArray());
      args.add(size); args.add((long) (page - 1) * size);
      var list = jdbc.queryForList("SELECT b.*,coalesce(m.role, CASE WHEN b.owner_id=? THEN 'owner' ELSE 'admin' END) AS role,m.approval_status,m.is_guardian,(SELECT coalesce(nullif(u.nick_name,''),u.name,u.username) FROM base_sys_user u WHERE u.id=b.owner_id) owner_name,(SELECT count(*) FROM ledger_family_member x WHERE x.ledger_id=b.id AND x.status='active' AND x.approval_status='approved') member_count,(SELECT count(*) FROM ledger_account a WHERE a.ledger_id=b.id AND NOT a.is_deleted) account_count,(SELECT count(*) FROM ledger_record r WHERE r.ledger_id=b.id AND NOT r.is_deleted) record_count,(SELECT coalesce(sum(current_balance),0) FROM ledger_account a WHERE a.ledger_id=b.id AND NOT a.is_deleted) net_assets" + from + " ORDER BY b.created_at DESC LIMIT ? OFFSET ?", prependArg(user, args));
      return Map.of("list", list, "total", total, "summary", Map.of("total", total), "actorId", user);
    });
  }

  private Object[] prependArg(Object first, List<Object> rest) {
    List<Object> all = new ArrayList<>(rest.size() + 1);
    all.add(first);
    all.addAll(rest);
    return all.toArray();
  }

  @Override
  public Object create(Map<String, Object> body) {
    return transaction(() -> {
      long user = access().currentUser();
      if (HpwtopSecurityUtil.getCurrentUserType() != UserTypeEnum.ADMIN) throw new HpwtopException("家庭账本需要系统用户账号", 403);
      String bookType = Objects.toString(body.get("bookType"), "family").strip();
      if (!Set.of("personal", "family").contains(bookType)) fail("账本类型无效");
      boolean isSystem = isAdminRole(user) && Boolean.TRUE.equals(body.get("isSystem"));
      if (!isSystem) {
        if ("personal".equals(bookType)) {
          Integer existingPersonal = jdbc.queryForObject("SELECT count(*) FROM ledger_book WHERE owner_id=? AND owner_type='ADMIN' AND book_type='personal' AND status<>'deleted' AND COALESCE(is_system,false)=false", Integer.class, user);
          if (existingPersonal != null && existingPersonal > 0) fail("您已拥有个人账本，无法重复创建");
        } else {
          Integer existing = jdbc.queryForObject("SELECT count(*) FROM ledger_book b JOIN ledger_family_member m ON m.ledger_id=b.id WHERE m.user_id=? AND m.status='active' AND b.book_type='family' AND b.status<>'deleted' AND COALESCE(b.is_system,false)=false", Integer.class, user);
          if (existing != null && existing > 0) fail("每个用户最多只能拥有一个家庭账本，无法重复创建");
        }
      }
      String bookName = name(body);
      long book = jdbc.queryForObject("INSERT INTO ledger_book(name,short_name,owner_id,owner_type,book_type,is_system) VALUES(?,?,?,'ADMIN',?,?) RETURNING id", Long.class, bookName, shortName(body, bookName), user, bookType, isSystem);
      jdbc.update("INSERT INTO ledger_family_member(ledger_id,user_id,role) VALUES(?,?,'owner')", book, user);
      // 家庭账本只初始化唯一一份公共账户类型与收支分类树（is_system=true 的系统预设模板账本不重复复制）
      if (!isSystem) {
        ledgerUserInitService.initDefaultLedgerDataForBook(book, user, user);
      }
      return Map.of("id", book);
    });
  }

  @Override
  public Object members(long book) {
    return transaction(() -> {
      long user = access().currentUser();
      String role;
      if (isAllDataScope()) {
        var books = jdbc.queryForList("SELECT owner_id FROM ledger_book WHERE id=?", book);
        if (books.isEmpty()) fail("账本不存在");
        Object ownerId = books.get(0).get("owner_id");
        role = (ownerId != null && Long.parseLong(ownerId.toString()) == user) ? "owner" : "admin";
      } else {
        var scope = access().resolve(book, false);
        role = scope.role();
      }
      var guardianRows = jdbc.queryForList(
          "SELECT is_guardian FROM ledger_family_member WHERE ledger_id=? AND user_id=?",
          book, user);
      boolean guardian = !guardianRows.isEmpty() && Boolean.TRUE.equals(guardianRows.get(0).get("is_guardian"));
      var list = jdbc.queryForList(
          "SELECT m.*,u.username,coalesce(nullif(u.nick_name,''),u.name,u.username) AS display_name,u.status AS account_status FROM ledger_family_member m JOIN base_sys_user u ON u.id=m.user_id WHERE m.ledger_id=? ORDER BY m.id",
          book);
      return Map.of("role", role, "isGuardian", guardian, "members", list);
    });
  }

  @Override
  public Object action(long book, String action, Map<String, Object> body, String ignoredKey) {
    return transaction(() -> {
      if (action.equals("apply")) return apply(book);
      if (action.equals("update")) {
        long user = access().currentUser();
        if (!isAllDataScope()) {
          var scope = access().resolve(book, true);
          manager(scope);
        }
        var rows = jdbc.queryForList("SELECT id, book_type, is_system FROM ledger_book WHERE id=? FOR UPDATE", book);
        if (rows.isEmpty()) fail("账本不存在");
        Map<String, Object> existing = rows.get(0);
        String nextName = name(body);
        String nextShortName = shortName(body, nextName);
        String nextBookType = body.containsKey("bookType")
            ? Objects.toString(body.get("bookType"), "").strip()
            : Objects.toString(existing.get("book_type"), "family");
        if (!Set.of("personal", "family").contains(nextBookType)) fail("账本类型无效");
        boolean nextIsSystem = isAdminRole(user) && body.containsKey("isSystem")
            ? Boolean.TRUE.equals(body.get("isSystem"))
            : Boolean.TRUE.equals(existing.get("is_system"));
        jdbc.update(
            "UPDATE ledger_book SET name=?,short_name=?,book_type=?,is_system=?,updated_at=now() WHERE id=?",
            nextName, nextShortName, nextBookType, nextIsSystem, book);
        return Map.of("ok", true);
      }
      var scope = access().resolve(book, !Set.of("restore", "delete", "leave").contains(action));
      jdbc.queryForObject("SELECT id FROM ledger_book WHERE id=? FOR UPDATE", Long.class, book);
      if (action.equals("rename")) {
        manager(scope);
        String nextName = name(body);
        if (body.containsKey("shortName")) {
          jdbc.update("UPDATE ledger_book SET name=?,short_name=?,updated_at=now() WHERE id=?", nextName, shortName(body, nextName), book);
        } else {
          jdbc.update("UPDATE ledger_book SET name=?,updated_at=now() WHERE id=?", nextName, book);
        }
        return Map.of("ok", true);
      }
      if (scope.personal()) fail("个人账本不支持成员操作");
      if (action.equals("leave")) {
        if (scope.role().equals("owner")) fail("创建者须先转让账本");
        jdbc.update("UPDATE ledger_family_member SET status='left',left_at=now() WHERE ledger_id=? AND user_id=?", book, scope.sourceUserId());
        return Map.of("ok", true);
      }
      if (action.equals("member-review")) {
        boolean guardian = Boolean.TRUE.equals(jdbc.queryForObject("SELECT is_guardian FROM ledger_family_member WHERE ledger_id=? AND user_id=?", Boolean.class, book, scope.sourceUserId()));
        if (!guardian) throw new HpwtopException("仅家长可审批", 403);
        String decision = Objects.toString(body.get("approvalStatus"), "");
        if (!Set.of("approved", "rejected").contains(decision)) fail("审批结果无效");
        if (jdbc.update("UPDATE ledger_family_member SET approval_status=?,approved_by=?,approved_at=now() WHERE ledger_id=? AND user_id=? AND approval_status='pending' AND status='active' AND NOT is_guardian", decision, scope.sourceUserId(), book, id(body, "userId")) != 1) fail("没有待审批的成员，请刷新");
        return Map.of("ok", true);
      }
      manager(scope);
      if (Set.of("archive", "delete", "restore").contains(action)) {
        if (!scope.role().equals("owner") && !isAdminRole(scope.sourceUserId())) throw new HpwtopException("仅创建者或管理员可操作", 403);
        String nextStatus = action.equals("delete") ? "deleted" : (action.equals("archive") ? "archived" : "active");
        jdbc.update("UPDATE ledger_book SET status=?,updated_at=now() WHERE id=?", nextStatus, book);
        return Map.of("ok", true);
      }
      long user = id(body, "userId");
      var members = jdbc.queryForList("SELECT * FROM ledger_family_member WHERE ledger_id=? AND user_id=?", book, user);
      var old = members.isEmpty() ? null : members.get(0);
      if (action.equals("member-add")) {
        if (jdbc.queryForObject("SELECT count(*) FROM base_sys_user WHERE id=? AND status=1", Integer.class, user) != 1) fail("系统用户不存在或已停用");
        if (old != null && old.get("status").equals("active")) fail("该用户已是成员");
      } else if (old == null || !old.get("status").equals("active")) fail("成员不存在");
      if (action.equals("ownership")) {
        if (!scope.role().equals("owner")) throw new HpwtopException("仅创建者可转让", 403);
        if (user == scope.sourceUserId()) fail("已经是创建者");
        if (!"approved".equals(old.get("approval_status"))) fail("只能转让给审批通过的成员");
        jdbc.update("UPDATE ledger_family_member SET role='admin',is_guardian=false WHERE ledger_id=? AND role='owner'", book);
        jdbc.update("UPDATE ledger_family_member SET role='owner',is_guardian=true WHERE ledger_id=? AND user_id=?", book, user);
        jdbc.update("UPDATE ledger_book SET owner_id=?,updated_at=now() WHERE id=?", user, book);
      } else {
        if (old != null && (old.get("role").equals("owner") || old.get("role").equals("admin") && !scope.role().equals("owner"))) throw new HpwtopException("无权修改该成员", 403);
        if (action.equals("member-remove")) jdbc.update("UPDATE ledger_family_member SET status='removed',left_at=now() WHERE ledger_id=? AND user_id=?", book, user);
        else if (Set.of("member-add", "member-role").contains(action)) {
          String role = Objects.toString(body.get("role"), "editor");
          if (!Set.of("admin", "editor", "viewer").contains(role) || role.equals("admin") && !scope.role().equals("owner")) fail("不能授予该角色");
          if (action.equals("member-role")) {
            if (!"approved".equals(old.get("approval_status"))) fail("待审批成员不能调整权限");
            jdbc.update("UPDATE ledger_family_member SET role=? WHERE ledger_id=? AND user_id=?", role, book, user);
          } else if (old == null) {
            jdbc.update("INSERT INTO ledger_family_member(ledger_id,user_id,role) VALUES(?,?,?)", book, user, role);
          } else {
            jdbc.update("UPDATE ledger_family_member SET role=?,status='active',approval_status='pending',approved_by=null,approved_at=null,joined_at=now(),left_at=null WHERE ledger_id=? AND user_id=?", role, book, user);
          }
        } else fail("不支持的操作");
      }
      return Map.of("ok", true);
    });
  }

  private Object apply(long book) {
    long user = access().currentUser();
    if (HpwtopSecurityUtil.getCurrentUserType() != UserTypeEnum.ADMIN) throw new HpwtopException("请使用系统用户申请", 403);
    var rows = jdbc.queryForList("SELECT id FROM ledger_book WHERE id=? AND book_type='family' AND status='active' FOR UPDATE", book);
    if (rows.isEmpty()) fail("家庭账本不存在或已归档");
    var existing = jdbc.queryForList("SELECT * FROM ledger_family_member WHERE ledger_id=? AND user_id=?", book, user);
    if (!existing.isEmpty() && "active".equals(existing.get(0).get("status")) && Set.of("pending", "approved").contains(existing.get(0).get("approval_status"))) fail("已经申请或已是成员");
    if (existing.isEmpty()) jdbc.update("INSERT INTO ledger_family_member(ledger_id,user_id,role) VALUES(?,?,'editor')", book, user);
    else jdbc.update("UPDATE ledger_family_member SET role='editor',status='active',approval_status='pending',approved_by=null,approved_at=null,joined_at=now(),left_at=null WHERE ledger_id=? AND user_id=?", book, user);
    return Map.of("ok", true);
  }
}
