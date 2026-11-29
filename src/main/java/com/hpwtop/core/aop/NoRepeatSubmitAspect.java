package com.hpwtop.core.aop;

import com.hpwtop.core.annotation.NoRepeatSubmit;
import com.hpwtop.core.exception.HpwtopPreconditions;
import com.hpwtop.core.lock.HpwtopLock;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Aspect
@Component
@RequiredArgsConstructor
public class NoRepeatSubmitAspect {

    private final HpwtopLock hpwtopLock;

    @Around("@annotation(noRepeatSubmit)")
    public Object around(ProceedingJoinPoint joinPoint, NoRepeatSubmit noRepeatSubmit) throws Throwable {
        HttpServletRequest request = ((ServletRequestAttributes) Objects.requireNonNull(
            RequestContextHolder.getRequestAttributes())).getRequest();
        String key = request.getRequestURI() + ":" + HpwtopSecurityUtil.getCurrentUserId();
        // 加锁
        HpwtopPreconditions.check(!hpwtopLock.tryLock(key, Duration.ofMillis(noRepeatSubmit.expireTime())), "请勿重复操作");
        try {
            return joinPoint.proceed();
        } finally {
            // 移除锁
            hpwtopLock.unlock(key);
        }
    }
}
