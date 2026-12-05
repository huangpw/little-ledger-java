package com.hpwtop.modules.ledger.security;

import java.lang.reflect.Method;
import java.util.*;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.springframework.stereotype.Component;

/** 将旧表单的占位账本ID替换为服务端已验证的范围，并禁止转移归属。 */
@Aspect
@Component
public class LedgerBookServiceAspect {
  @Around("execution(public * com.hpwtop.modules.ledger.service.impl.*.*(..))")
  public Object scope(ProceedingJoinPoint point) throws Throwable {
    var scope = LedgerBookScope.current();
    if (scope != null) {
      for (Object arg : point.getArgs()) {
        if (arg == null
            || !arg.getClass().getPackageName().equals("com.hpwtop.modules.ledger.model.form"))
          continue;
        try {
          Method method = arg.getClass().getMethod("setLedgerId", Long.class);
          method.invoke(arg, scope.ledgerId());
        } catch (NoSuchMethodException ignored) {
        }
        try {
          Method method = arg.getClass().getMethod("setUserId", Long.class);
          method.invoke(arg, scope.personal() ? scope.sourceUserId() : null);
        } catch (NoSuchMethodException ignored) {
        }
      }
    }
    return point.proceed();
  }
}
