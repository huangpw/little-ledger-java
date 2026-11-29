package com.hpwtop.core.request;

import com.hpwtop.core.annotation.HpwtopRestController;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;

/**
 * 通用方法rest接口
 */
@Component
public class RestInterceptor implements HandlerInterceptor {
    private final static String[] rests = { "add", "delete", "update", "info", "list", "page" };

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 判断有无通用方法
        if (handler instanceof HandlerMethod) {
            HandlerMethod handlerMethod = (HandlerMethod) handler;
            HpwtopRestController hpwtopRestController = handlerMethod.getBeanType().getAnnotation(HpwtopRestController.class);
            if (null != hpwtopRestController) {
                String[] urls = request.getRequestURI().split("/");
                String rest = urls[urls.length - 1];
                if (Arrays.asList(rests).contains(rest)) {
                    if (!Arrays.asList(hpwtopRestController.api()).contains(rest)) {
                        response.setStatus(HttpStatus.NOT_FOUND.value());
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
