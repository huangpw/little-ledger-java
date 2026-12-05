package com.hpwtop.modules.base.controller.admin;

import cn.hutool.core.util.StrUtil;
import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.notify.MailNotifyService;
import com.hpwtop.core.request.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 基础消息通知接口（标准 SMTP 邮件发送等，需登录鉴权）
 */
@RequiredArgsConstructor
@Tag(name = "基础通知", description = "基础电子邮箱发送能力")
@HpwtopRestController("/base/comm/notify")
public class AdminBaseNotifyController {

    private final MailNotifyService mailNotifyService;

    @Operation(summary = "发送基础电子邮件（SMTP）")
    @PostMapping("/sendMail")
    public R<Object> sendMail(@RequestBody Map<String, Object> body) {
        String to = body == null || body.get("to") == null ? "" : body.get("to").toString();
        String subject = body == null || body.get("subject") == null ? "" : body.get("subject").toString();
        String content = body == null || body.get("content") == null ? "" : body.get("content").toString();
        boolean html = body != null && Boolean.TRUE.equals(body.get("html"));
        if (html) {
            mailNotifyService.sendHtml(to, subject, content);
        } else {
            mailNotifyService.sendText(to, subject, content);
        }
        return R.ok(Map.of("to", StrUtil.trim(to), "sent", true));
    }

    @Operation(summary = "发送邮箱验证码（SMTP）")
    @PostMapping("/sendMailCode")
    public R<Object> sendMailCode(@RequestBody Map<String, Object> body) {
        String to = body == null || body.get("to") == null ? "" : body.get("to").toString();
        String code = body == null || body.get("code") == null ? "" : body.get("code").toString().trim();
        if (StrUtil.isBlank(code)) {
            code = String.valueOf(java.util.concurrent.ThreadLocalRandom.current().nextInt(100000, 1000000));
        }
        int expireMinutes = 5;
        if (body != null && body.get("expireMinutes") != null) {
            try {
                expireMinutes = Integer.parseInt(body.get("expireMinutes").toString());
            } catch (NumberFormatException ignored) {
            }
        }
        String scene = body == null || body.get("scene") == null ? "安全验证" : body.get("scene").toString();
        mailNotifyService.sendVerificationCode(to, code, expireMinutes, scene);
        return R.ok(Map.of("to", StrUtil.trim(to), "expireMinutes", Math.max(expireMinutes, 1), "sent", true));
    }
}
