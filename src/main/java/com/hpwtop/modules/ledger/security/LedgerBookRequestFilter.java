package com.hpwtop.modules.ledger.security;

import com.alibaba.fastjson2.JSON;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.R;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 旧业务接口统一注入个人账本范围。共享账本写入使用统一账本事务接口。 */
@Component
@Order(3)
@RequiredArgsConstructor
public class LedgerBookRequestFilter implements Filter {
  private final LedgerBookAccessService access;
  private final JdbcTemplate jdbc;
  private final DataScopeHelper dataScopeHelper;
  private static final Set<String> MODULES =
      Set.of(
          "account",
          "accountType",
          "category",
          "record",
          "record-ai-log",
          "recordAiLog",
          "transfer",
          "wish",
          "wish-ai-record",
          "wishAiRecord",
          "wish-link",
          "wishLink",
          "wish-vault",
          "wishVault",
          "reminder",
          "messageUser",
          "message-user");

  public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
      throws IOException, ServletException {
    HttpServletRequest request = (HttpServletRequest) req;
    String[] parts = request.getRequestURI().split("/");
    if (parts.length < 3 || !parts[1].equals("ledger") || !MODULES.contains(parts[2])) {
      chain.doFilter(req, res);
      return;
    }
    try {
      Long id = null;
      String header = request.getHeader("X-Ledger-Id");
      if (header != null && !header.isBlank()) id = Long.valueOf(header.trim());
      Object params = request.getAttribute("requestParams");
      if ((id == null || id <= 0) && params instanceof Map<?, ?> map && map.get("ledgerId") != null) {
        String rawLedgerId = map.get("ledgerId").toString().trim();
        if (!rawLedgerId.isEmpty()) id = Long.valueOf(rawLedgerId);
      }
      Long selected = (id != null && id > 0) ? id : null;
      String action = parts.length > 3 ? parts[3] : "";
      boolean isCreate = Set.of("add", "save", "saveWithLinks", "recognize").contains(action);
      boolean write =
          parts.length > 3
              && Set.of(
                      "add",
                      "update",
                      "delete",
                      "adopt",
                      "recognize",
                      "markRead",
                      "readAll",
                      "parse", "saveWithLinks", "save", "updateStatus")
                  .contains(action);
      var scope =
          new TransactionTemplate(
                  new DataSourceTransactionManager(Objects.requireNonNull(jdbc.getDataSource())))
              .execute(status -> access.resolve(selected, write));
      var dataScope = dataScopeHelper.currentScope();
      boolean isAllScope = HpwtopSecurityUtil.isSuperAdmin() || dataScope.isAll();
      // 暂先注释 2=部门及子部门数据、3=本部门数据、5=自定义部门数据，仅保留 1=全部数据 与 4=本人数据：
      // boolean isDeptScope = !isAllScope && dataScope.isMultiUserScope();
      // if (!isCreate && (isAllScope || (isDeptScope && scope != null && scope.personal()))) {
      // 超级管理员/全部数据权限对 accountType、category 新增/修改允许按表单选择的 ledgerId（0=系统预设或指定账本）保存
      if (isAllScope && (!isCreate || "accountType".equals(parts[2]) || "category".equals(parts[2]))) {
        LedgerBookScope.clear();
      } else {
        LedgerBookScope.set(scope);
      }
      if (scope != null && !scope.personal() && write
          && Set.of("account", "accountType", "category").contains(parts[2])
          && !Set.of("owner", "admin").contains(scope.role()))
        throw new HpwtopException("仅账本创建者或管理员可以管理账户和分类", 403);
      chain.doFilter(req, res);
    } catch (HpwtopException ex) {
      HttpServletResponse response = (HttpServletResponse) res;
      response.setContentType("application/json;charset=UTF-8");
      response
          .getWriter()
          .write(
              JSON.toJSONString(
                  java.util.Map.of("code", ex.getCode(), "message", ex.getMessage())));
    } catch (NumberFormatException ex) {
      ((HttpServletResponse) res).setStatus(400);
      res.setContentType("application/json;charset=UTF-8");
      res.getWriter().write(JSON.toJSONString(R.error("账本ID无效")));
    } finally {
      LedgerBookScope.clear();
    }
  }
}
