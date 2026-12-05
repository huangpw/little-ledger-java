package com.hpwtop.modules.ledger.security;

import java.sql.Connection;
import java.util.*;
import java.util.regex.*;
import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.plugin.*;
import org.apache.ibatis.reflection.SystemMetaObject;
import org.springframework.stereotype.Component;

/** 为旧MyBatis业务查询加上强制账本范围，覆盖手写SQL/关联查询及详情ID访问。 */
@Component
@Intercepts(
    @Signature(
        type = StatementHandler.class,
        method = "prepare",
        args = {Connection.class, Integer.class}))
public class LedgerBookSqlInterceptor implements Interceptor {
  private static final Set<String> TABLES =
      Set.of(
          "ledger_account",
          "ledger_account_type",
          "ledger_category",
          "ledger_record",
          "ledger_record_ai_log",
          "ledger_transfer",
          "ledger_wish",
          "ledger_wish_ai_record",
          "ledger_wish_link",
          "ledger_wish_vault",
          "ledger_reminder");
  private static final Pattern FROM =
      Pattern.compile("(?i)\\b(FROM|JOIN)\\s+(\"?(ledger_[a-z_]+)\"?)");

  public Object intercept(Invocation invocation) throws Throwable {
    var scope = LedgerBookScope.current();
    if (scope != null) {
      var handler = (StatementHandler) invocation.getTarget();
      var bound = handler.getBoundSql();
      String sql = bound.getSql();
      SystemMetaObject.forObject(bound).setValue("sql", rewrite(sql, scope));
    }
    return invocation.proceed();
  }

  public static String rewrite(String sql, LedgerBookScope.Scope scope) {
    if (sql.stripLeading().toUpperCase(Locale.ROOT).startsWith("SELECT")) {
      Matcher matcher = FROM.matcher(sql);
      StringBuffer result = new StringBuffer();
      while (matcher.find()) {
        String table = matcher.group(3).toLowerCase(Locale.ROOT);
        if (!TABLES.contains(table)) continue;
        String tail = sql.substring(matcher.end()).stripLeading();
        String word = tail.split("[\\s,();]", 2)[0].replace("\"", "").toUpperCase(Locale.ROOT);
        boolean alias =
            !word.isEmpty()
                && !Set.of(
                        "WHERE", "LEFT", "RIGHT", "INNER", "JOIN", "ON", "GROUP", "ORDER", "LIMIT",
                        "OFFSET", "FOR", "UNION", "HAVING")
                    .contains(word);
        matcher.appendReplacement(
            result,
            Matcher.quoteReplacement(
                matcher.group(1)
                    + " (SELECT * FROM "
                    + matcher.group(2)
                    + " WHERE "
                    + predicate(table, scope)
                    + ")"
                    + (alias ? "" : " " + matcher.group(2))));
      }
      matcher.appendTail(result);
      return result.toString();
    }
    Matcher mutation =
        Pattern.compile("(?is)^\\s*(?:UPDATE|DELETE FROM)\\s+\"?(ledger_[a-z_]+)\"?\\b")
            .matcher(sql);
    if (mutation.find() && TABLES.contains(mutation.group(1))) {
      // MyBatis mutation statements are single-table; wrap their WHERE to preserve OR precedence.
      Matcher whereMatch = Pattern.compile("(?i)\\bWHERE\\b").matcher(sql);
      int where = whereMatch.find() ? whereMatch.start() : -1;
      int returning = sql.toUpperCase(Locale.ROOT).lastIndexOf(" RETURNING ");
      int end = returning < 0 ? sql.length() : returning;
      String tail = returning < 0 ? "" : sql.substring(returning);
      String check = predicate(mutation.group(1), scope);
      if (Set.of("ledger_category", "ledger_account_type").contains(mutation.group(1)))
        check =
            "ledger_id="
                + scope.ledgerId()
                + (scope.personal() ? " AND user_id=" + scope.sourceUserId() + " AND user_type='" + scope.userType() + "'" : "")
                + " AND is_system=false";
      if (where < 0) return sql.substring(0, end) + " WHERE " + check + tail;
      return sql.substring(0, where)
          + " WHERE ("
          + sql.substring(where + 5, end)
          + ") AND ("
          + check
          + ")"
          + tail;
    }
    return sql;
  }

  public static String predicate(String table, LedgerBookScope.Scope scope) {
    String own = "ledger_id=" + scope.ledgerId();
    if (scope.personal())
      own += " AND user_id=" + scope.sourceUserId() + " AND user_type='" + scope.userType() + "'";
    if (Set.of("ledger_record_ai_log", "ledger_wish_ai_record", "ledger_reminder").contains(table))
      own =
          "ledger_id="
              + scope.ledgerId()
              + " AND user_id="
              + scope.sourceUserId()
              + " AND user_type='"
              + scope.userType()
              + "'";
    if (Set.of("ledger_category", "ledger_account_type").contains(table))
      own = "((" + own + ") OR (ledger_id=0 AND user_id=0 AND is_system=true))";
    return own;
  }
}
