package com.hpwtop.modules.ledger.security;

import java.util.*;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.springframework.stereotype.Component;

/** 保证旧业务新增数据带有可信的用户域与账本ID。 */
@Aspect
@Component
public class LedgerEntityInsertAspect {
  @Around("execution(* com.mybatisflex.core.BaseMapper.insert*(..))")
  public Object insert(ProceedingJoinPoint point) throws Throwable {
    var scope = LedgerBookScope.current();
    if (scope != null) for (Object arg : point.getArgs()) stamp(arg, scope);
    return point.proceed();
  }

  private void stamp(Object entity, LedgerBookScope.Scope scope) throws Exception {
    if (entity instanceof Collection<?> list) {
      for (Object e : list) stamp(e, scope);
      return;
    }
    if (entity == null
        || !entity.getClass().getPackageName().equals("com.hpwtop.modules.ledger.model.entity"))
      return;
    try {
      entity.getClass().getMethod("setLedgerId", Long.class).invoke(entity, scope.ledgerId());
    } catch (NoSuchMethodException ignored) {
    }
    try {
      entity.getClass().getMethod("setUserType", String.class).invoke(entity, scope.userType());
    } catch (NoSuchMethodException ignored) {
    }
    try {
      entity.getClass().getMethod("setUserId", Long.class).invoke(entity, scope.sourceUserId());
    } catch (NoSuchMethodException ignored) {
    }
  }
}
