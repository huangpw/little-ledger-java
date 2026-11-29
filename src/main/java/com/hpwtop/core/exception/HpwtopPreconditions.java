package com.hpwtop.core.exception;

import cn.hutool.core.util.ObjectUtil;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.I18nUtil;
import java.util.Arrays;
import java.util.Optional;
import lombok.Getter;
import lombok.Setter;

/**
 * 校验处理
 */
public class HpwtopPreconditions {

    /**
     * 条件如果为真 就抛异常 如 HpwtopPreconditions.check(StrUtil.isEmptyIfStr(name), 500,
     * "名称不能为空"); name 字段如果为 null或空字符串，就抛异常
     */
    public static void check(boolean flag, int code, String message, Object... arguments) {
        if (flag) {
            throw getHpwtopException(message, code, arguments);
        }
    }

    public static void check(boolean flag, String message, Object... arguments) {
        if (flag) {
            throw getHpwtopException(message, arguments);
        }
    }

    public static void alwaysThrow(String message, Object... arguments) {
        throw getHpwtopException(message, arguments);
    }

    private static HpwtopException getHpwtopException(String message, Object... arguments) {
        Optional<Object> first = Arrays.stream(arguments).filter(o -> o instanceof Throwable)
            .findFirst();
        return new HpwtopException(formatMessage(message, arguments), (Throwable) first.orElse(null));
    }

    private static HpwtopException getHpwtopException(String message, int code,  Object... arguments) {
        Optional<Object> first = Arrays.stream(arguments).filter(o -> o instanceof Throwable)
            .findFirst();
        return new HpwtopException(formatMessage(message, arguments), code, (Throwable) first.orElse(null));
    }


    /**
     * 返回data
     */
    public static void returnData(boolean flag, Object data) {
        if (flag) {
            throw new HpwtopException(data);
        }
    }

    public static void returnData(Object data) {
        returnData(true, data);
    }

    public static void returnNoData(Object object) {
        if (ObjectUtil.isEmpty(object)) {
            R r = R.ok();
            throw new HpwtopException(r.getMessage(), r.getCode());
        }
    }

    /**
     * 对象如果为空 就抛异常
     */
    public static void checkEmpty(Object object, String message, Object... arguments) {
        check(ObjectUtil.isEmpty(object), formatMessage(message, arguments));
    }

    public static void checkEmpty(Object object) {
        check(ObjectUtil.isEmpty(object), "参数不能为空");
    }

    private static String formatMessage(String messagePattern, Object... arguments) {
        messagePattern = I18nUtil.getI18nMsg(messagePattern);
        StringBuilder sb = new StringBuilder();
        int argumentIndex = 0;
        int placeholderIndex = messagePattern.indexOf("{}");
        while (placeholderIndex != -1) {
            sb.append(messagePattern, 0, placeholderIndex);
            if (argumentIndex < arguments.length) {
                sb.append(arguments[argumentIndex++]);
            } else {
                sb.append("{}"); // 如果参数不足，保留原样
            }
            messagePattern = messagePattern.substring(placeholderIndex + 2);
            placeholderIndex = messagePattern.indexOf("{}");
        }
        sb.append(messagePattern); // 添加剩余部分
        return sb.toString();
    }

    @Setter
    @Getter
    public static class ReturnData {
        private Integer type;
        private String message;

        public ReturnData(Integer type, String message, Object... arguments) {
            this.type = type;
            this.message = formatMessage(message, arguments);
        }
    }
}
