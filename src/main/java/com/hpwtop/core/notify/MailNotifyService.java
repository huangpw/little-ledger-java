package com.hpwtop.core.notify;

/**
 * 基础电子邮箱发送服务（标准 SMTP，非第三方聚合推送）
 */
public interface MailNotifyService {
    /**
     * 发送纯文本邮件
     *
     * @param to      收件人邮箱
     * @param subject 邮件主题
     * @param content 邮件正文
     */
    void sendText(String to, String subject, String content);

    /**
     * 发送 HTML 富文本邮件
     *
     * @param to          收件人邮箱
     * @param subject     邮件主题
     * @param htmlContent HTML 正文
     */
    void sendHtml(String to, String subject, String htmlContent);

    /**
     * 发送验证码邮件
     *
     * @param to            收件人邮箱
     * @param code          验证码
     * @param expireMinutes 有效分钟数
     * @param scene         业务场景说明（如：账号注册、安全验证）
     */
    void sendVerificationCode(String to, String code, int expireMinutes, String scene);
}
