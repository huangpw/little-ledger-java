package com.hpwtop.modules.ledger.security;

import com.hpwtop.core.enums.LedgerBookTypeEnum;

/** 请求内账本范围。与部门数据权限独立，退出请求即清理，不缓存成员角色。 */
public final class LedgerBookScope {
  private LedgerBookScope() {}

  public record Scope(
      long ledgerId,
      long sourceUserId,
      String userType,
      LedgerBookTypeEnum type,
      String role,
      String status) {
    public boolean personal() {
      return type == LedgerBookTypeEnum.PERSONAL;
    }
  }

  private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();

  public static Scope current() {
    return CURRENT.get();
  }

  public static void set(Scope scope) {
    CURRENT.set(scope);
  }

  public static void clear() {
    CURRENT.remove();
  }
}
