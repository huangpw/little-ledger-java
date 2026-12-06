package com.hpwtop.core.error;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 在请求入口写入 MDC 上下文（请求方法、路径、客户端 IP），供异常日志监听自动采集。
 */
@Component
@Order(5)
public class ErrorLogContextFilter implements Filter {

    public static final String MDC_METHOD = "errReqMethod";
    public static final String MDC_URI = "errReqUri";
    public static final String MDC_IP = "errReqIp";

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain chain)
        throws IOException, ServletException {
        if (servletRequest instanceof HttpServletRequest req) {
            MDC.put(MDC_METHOD, req.getMethod());
            String query = req.getQueryString();
            String uri = query == null || query.isBlank()
                ? req.getRequestURI()
                : req.getRequestURI() + "?" + query;
            MDC.put(MDC_URI, uri);
            MDC.put(MDC_IP, resolveClientIp(req));
        }
        try {
            chain.doFilter(servletRequest, servletResponse);
        } finally {
            MDC.remove(MDC_METHOD);
            MDC.remove(MDC_URI);
            MDC.remove(MDC_IP);
        }
    }

    private String resolveClientIp(HttpServletRequest req) {
        String forwarded = req.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            return (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
        }
        String realIp = req.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return req.getRemoteAddr();
    }
}
