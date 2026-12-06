package com.hpwtop.core.error;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.AppenderBase;
import com.hpwtop.core.security.jwt.JwtUser;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 自定义 Logback Appender：监听所有 ERROR 级别日志并异步交给 ErrorMonitorService 落库和发邮件告警。
 */
public class ErrorLogbackAppender extends AppenderBase<ILoggingEvent> {

    private final ErrorMonitorService monitorService;

    public ErrorLogbackAppender(ErrorMonitorService monitorService) {
        this.monitorService = monitorService;
        setName("HPWTOP_ERROR_MONITOR_APPENDER");
    }

    @Override
    protected void append(ILoggingEvent event) {
        if (event == null || event.getLevel() == null || !event.getLevel().isGreaterOrEqual(Level.ERROR)) {
            return;
        }
        if (ErrorMonitorService.isHandlingCurrentThread()) {
            return;
        }

        String loggerName = event.getLoggerName();
        if (monitorService.shouldIgnoreLogger(loggerName)) {
            return;
        }

        String exceptionClass = "";
        String stackTrace = "";
        String topFrame = "";
        IThrowableProxy throwable = event.getThrowableProxy();
        if (throwable != null) {
            exceptionClass = throwable.getClassName() == null ? "" : throwable.getClassName();
            stackTrace = ThrowableProxyUtil.asString(throwable);
            if (throwable.getStackTraceElementProxyArray() != null
                && throwable.getStackTraceElementProxyArray().length > 0) {
                topFrame = throwable.getStackTraceElementProxyArray()[0].getSTEAsString();
            }
        }

        Map<String, String> mdc = event.getMDCPropertyMap();
        String reqMethod = mdc != null ? mdc.get(ErrorLogContextFilter.MDC_METHOD) : null;
        String reqUri = mdc != null ? mdc.get(ErrorLogContextFilter.MDC_URI) : null;
        String clientIp = mdc != null ? mdc.get(ErrorLogContextFilter.MDC_IP) : null;

        Long userId = null;
        String userName = null;
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof JwtUser jwtUser) {
                userId = jwtUser.getUserId();
                userName = jwtUser.getUsername();
            }
        } catch (Exception ignored) {
        }

        ErrorMonitorService.ErrorEvent payload = new ErrorMonitorService.ErrorEvent(
            reqUri != null && !reqUri.isBlank() ? "http" : "logback",
            loggerName == null ? "" : loggerName,
            event.getThreadName() == null ? "" : event.getThreadName(),
            exceptionClass,
            event.getFormattedMessage() == null ? "" : event.getFormattedMessage(),
            stackTrace,
            topFrame,
            reqMethod,
            reqUri,
            clientIp,
            userId,
            userName
        );
        monitorService.captureAsync(payload);
    }
}
