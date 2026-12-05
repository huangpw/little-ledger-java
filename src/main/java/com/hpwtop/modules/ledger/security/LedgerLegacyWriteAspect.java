package com.hpwtop.modules.ledger.security;

import com.mybatisflex.core.row.Db;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 原有业务写入按账本串行，余额和业务记录共用原服务事务。 */
@Aspect
@Component
@RequiredArgsConstructor
public class LedgerLegacyWriteAspect {
  private final PlatformTransactionManager transactionManager;

  @Around("execution(public * com.hpwtop.modules.ledger.service.impl.*.*(..))")
  public Object write(ProceedingJoinPoint point) throws Throwable {
    var scope = LedgerBookScope.current();
    String operation = point.getSignature().getName();
    if (scope == null
        || !Set.of("add", "update", "delete", "adopt", "saveWithLinks", "recognize", "parse").contains(operation)) {
      return point.proceed();
    }
    try {
      return new TransactionTemplate(transactionManager).execute(status -> {
        Db.selectOneBySql("SELECT id FROM ledger_book WHERE id=? FOR UPDATE",
            scope.ledgerId());
        if (!scope.personal() && scope.role().equals("editor") && Set.of("update", "delete", "saveWithLinks").contains(operation)) {
          String service=point.getTarget().getClass().getSimpleName();
          String table=service.startsWith("LedgerRecordService")?"ledger_record":service.startsWith("LedgerTransferService")?"ledger_transfer":service.startsWith("LedgerWishService")?"ledger_wish":null;
          if(table!=null) for(Object arg:point.getArgs()) {
            java.util.List<?> ids=arg instanceof java.util.List<?> list?list:null;
            if(ids==null && arg!=null && arg.getClass().getPackageName().equals("com.hpwtop.modules.ledger.model.form")) {
              try { Object id=arg.getClass().getMethod("getId").invoke(arg); if(id!=null)ids=java.util.List.of(id); }catch(ReflectiveOperationException ignored){}
            }
            if(ids!=null)for(Object id:ids) {
              var row=Db.selectOneBySql("SELECT created_by FROM "+table+" WHERE ledger_id=? AND id=?",scope.ledgerId(),id);
              if(row==null || !(row.get("created_by") instanceof Number creator) || creator.longValue()!=scope.sourceUserId())
                throw new com.hpwtop.core.exception.HpwtopException("只能修改本人创建的数据",403);
            }
          }
        }
        Object result;
        try {
          result = point.proceed();
        } catch (Throwable failure) {
          throw new InvocationFailure(failure);
        }
        return result;
      });
    } catch (InvocationFailure failure) {
      throw failure.getCause();
    }
  }

  private static final class InvocationFailure extends RuntimeException {
    InvocationFailure(Throwable cause) {
      super(cause);
    }
  }
}
