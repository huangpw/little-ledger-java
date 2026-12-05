package com.hpwtop.core.notify.impl;

import cn.hutool.core.util.StrUtil;
import com.hpwtop.core.config.MailProperties;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.notify.MailNotifyService;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * 基于 Spring Boot JavaMailSender（标准 SMTP）的基础邮件发送实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmtpMailNotifyServiceImpl implements MailNotifyService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final MailProperties mailProperties;
    private final com.hpwtop.core.notify.record.NotifySendRecordService sendRecords;

    @Value("${spring.mail.username:}")
    private String springMailUsername;

    @Override
    public void sendText(String to, String subject, String content) {
        recordSend(to,subject,content,false,"text",null);
    }

    @Override
    public void sendHtml(String to, String subject, String htmlContent) {
        recordSend(to,subject,htmlContent,true,"html",null);
    }

    @Override
    public void sendVerificationCode(String to, String code, int expireMinutes, String scene) {
        String safeScene = StrUtil.blankToDefault(scene, "安全验证");
        String appName = StrUtil.blankToDefault(mailProperties.getFromName(), "拾账记");
        int minutes = Math.max(expireMinutes, 1);
        String subject = String.format("【%s】%s验证码", appName, safeScene);
        String html = """
            <div style="font-family:-apple-system,BlinkMacSystemFont,'PingFang SC','Microsoft YaHei',sans-serif;max-width:520px;margin:0 auto;padding:24px;border:1px solid #e5e7eb;border-radius:10px;color:#1f2937;">
              <h2 style="margin:0 0 12px;font-size:18px;color:#111827;">%s · %s</h2>
              <p style="margin:0 0 16px;font-size:14px;line-height:1.6;">您好，您本次操作的验证码为：</p>
              <div style="font-size:28px;font-weight:700;letter-spacing:6px;color:#2563eb;background:#f3f4f6;padding:14px 20px;border-radius:8px;text-align:center;margin-bottom:16px;">%s</div>
              <p style="margin:0;font-size:13px;color:#6b7280;line-height:1.6;">验证码 %d 分钟内有效，请勿泄露给他人。如非本人操作，请忽略此邮件。</p>
            </div>
            """.formatted(appName, safeScene, code, minutes);
        recordSend(to,subject,html,true,"verification",minutes);
    }

    private void recordSend(String to,String subject,String content,boolean html,String scene,Integer minutes) {
        long recordId=sendRecords.begin("email",scene,to==null?"":to.trim(),"verification".equals(scene)?subject:"普通邮件","smtp",minutes);
        try {
            doSend(to,subject,content,html);
            sendRecords.finish(recordId,true,null,null,null);
        } catch(RuntimeException ex) {
            sendRecords.finish(recordId,false,null,"SEND_FAILED","邮件发送失败，请检查SMTP配置与收件地址");
            throw ex;
        }
    }

    private void doSend(String to, String subject, String content, boolean html) {
        String recipient = to == null ? "" : to.trim();
        if (!EMAIL_PATTERN.matcher(recipient).matches()) {
            throw new HpwtopException("收件人邮箱格式无效", 400);
        }
        if (StrUtil.isBlank(subject)) {
            throw new HpwtopException("邮件主题不能为空", 400);
        }
        if (StrUtil.isBlank(content)) {
            throw new HpwtopException("邮件内容不能为空", 400);
        }
        if (!mailProperties.isEnabled()) {
            throw new HpwtopException("邮件发送服务未启用，请先在配置中设置 spring.mail.* 与 hpwtop.mail.enabled=true", 503);
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new HpwtopException("SMTP 邮件客户端未初始化，请检查 spring.mail.host 等配置", 500);
        }

        String fromAddress = StrUtil.isNotBlank(mailProperties.getFromAddress())
            ? mailProperties.getFromAddress().trim()
            : (springMailUsername == null ? "" : springMailUsername.trim());
        if (StrUtil.isBlank(fromAddress)) {
            throw new HpwtopException("发件人邮箱未配置（请配置 spring.mail.username 或 hpwtop.mail.from-address）", 500);
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            String fromName = StrUtil.blankToDefault(mailProperties.getFromName(), "拾账记");
            helper.setFrom(new InternetAddress(fromAddress, fromName, StandardCharsets.UTF_8.name()));
            helper.setTo(recipient);
            helper.setSubject(subject.trim());
            helper.setText(content, html);
            mailSender.send(message);
            log.info("SMTP 邮件已受理");
        } catch (HpwtopException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("SMTP 邮件发送失败 type={}",ex.getClass().getSimpleName());
            throw new HpwtopException("邮件发送失败，请检查SMTP配置与收件地址", 502);
        }
    }
}
