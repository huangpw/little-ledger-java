package com.hpwtop.core.error;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.hpwtop.core.config.MailProperties;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.notify.MailNotifyService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.slf4j.ILoggerFactory;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.util.HtmlUtils;

/**
 * 后端异常日志监听、落库与邮件告警服务。
 * 使用独立事务与独立异步线程池，避免阻塞主业务或产生递归死循环。
 */
@Service
@RequiredArgsConstructor
public class ErrorMonitorService {

    private static final ThreadLocal<Boolean> HANDLING = new ThreadLocal<>();
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String APPENDER_NAME = "HPWTOP_ERROR_MONITOR_APPENDER";

    private final JdbcTemplate jdbc;
    private final ErrorMonitorProperties props;
    private final MailProperties mailProperties;
    private final MailNotifyService mailNotifyService;

    @Value("${spring.profiles.active:local}")
    private String activeProfile;

    @Value("${spring.mail.username:}")
    private String springMailUsername;

    private ExecutorService executor;
    private Cache<String, Long> mailCooldownCache;
    private ErrorLogbackAppender appender;

    public record ErrorEvent(
        String source,
        String loggerName,
        String threadName,
        String exceptionClass,
        String errorMessage,
        String stackTrace,
        String topFrame,
        String requestMethod,
        String requestUri,
        String clientIp,
        Long userId,
        String userName
    ) {}

    public static boolean isHandlingCurrentThread() {
        return Boolean.TRUE.equals(HANDLING.get());
    }

    @PostConstruct
    public void init() {
        int cooldown = Math.max(props.getCooldownMinutes(), 1);
        this.mailCooldownCache = Caffeine.newBuilder()
            .expireAfterWrite(cooldown, TimeUnit.MINUTES)
            .maximumSize(2000)
            .build();
        this.executor = new ThreadPoolExecutor(
            1, 2, 60L, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(500),
            r -> {
                Thread t = new Thread(r, "error-monitor-worker");
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.DiscardPolicy()
        );
        ensureTableExists();
        ensureMenuExists();
        if (props.isEnabled()) {
            attachLogbackAppender();
        }
    }

    @PreDestroy
    public void destroy() {
        detachLogbackAppender();
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    public boolean shouldIgnoreLogger(String loggerName) {
        if (!props.isEnabled() || loggerName == null) {
            return true;
        }
        List<String> prefixes = props.getIgnoreLoggerPrefixes();
        if (prefixes == null) {
            return false;
        }
        for (String prefix : prefixes) {
            if (prefix != null && !prefix.isBlank() && loggerName.startsWith(prefix.trim())) {
                return true;
            }
        }
        return false;
    }

    public void captureAsync(ErrorEvent event) {
        if (!props.isEnabled() || event == null || executor == null || executor.isShutdown()) {
            return;
        }
        executor.execute(() -> processEvent(event, false));
    }

    /** 手动触发一条测试异常并立即入库 + 发邮件，供管理后台验证配置 */
    public Map<String, Object> triggerTestAlert(Long operatorId, String operatorName, String clientIp) {
        RuntimeException sample = new RuntimeException("这是一条测试异常告警（由异常管理页面手动触发）");
        StringBuilder sb = new StringBuilder();
        sb.append(sample).append("\n");
        for (StackTraceElement ste : sample.getStackTrace()) {
            sb.append("\tat ").append(ste).append("\n");
        }
        ErrorEvent event = new ErrorEvent(
            "test",
            ErrorMonitorService.class.getName(),
            Thread.currentThread().getName(),
            sample.getClass().getName(),
            sample.getMessage(),
            sb.toString(),
            sample.getStackTrace().length > 0 ? sample.getStackTrace()[0].toString() : "",
            "POST",
            "/admin/base/sys/errorLog/test",
            clientIp,
            operatorId,
            operatorName
        );
        return processEvent(event, true);
    }

    private Map<String, Object> processEvent(ErrorEvent event, boolean bypassCooldown) {
        HANDLING.set(true);
        try {
            String fingerprint = DigestUtil.md5Hex(
                StrUtil.nullToEmpty(event.exceptionClass()) + "|"
                    + StrUtil.nullToEmpty(event.loggerName()) + "|"
                    + StrUtil.nullToEmpty(event.topFrame()) + "|"
                    + trim(StrUtil.nullToEmpty(event.errorMessage()), 120)
            );

            List<String> recipients = resolveRecipients();
            boolean shouldMail = props.isMailEnabled() && mailProperties.isEnabled() && !recipients.isEmpty();
            String mailStatus;
            if (!shouldMail) {
                mailStatus = "skipped";
            } else if (!bypassCooldown && mailCooldownCache.getIfPresent(fingerprint) != null) {
                mailStatus = "throttled";
            } else {
                mailStatus = "pending";
            }

            String mailTo = String.join(",", recipients);
            String stackTrace = trim(event.stackTrace(), Math.max(props.getMaxStackTraceLength(), 1000));
            String errorMsg = trim(event.errorMessage(), 2000);

            Long id = independent(() -> jdbc.queryForObject(
                "INSERT INTO base_sys_error_log("
                    + "app_env,source,logger_name,thread_name,exception_class,error_message,stack_trace,"
                    + "request_method,request_uri,client_ip,user_id,user_name,fingerprint,mail_status,mail_to"
                    + ") VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) RETURNING id",
                Long.class,
                trim(activeProfile, 32),
                trim(event.source(), 32),
                trim(event.loggerName(), 255),
                trim(event.threadName(), 128),
                trim(event.exceptionClass(), 255),
                errorMsg == null ? "" : errorMsg,
                stackTrace == null ? "" : stackTrace,
                trim(event.requestMethod(), 16),
                trim(event.requestUri(), 500),
                trim(event.clientIp(), 64),
                event.userId(),
                trim(event.userName(), 64),
                fingerprint,
                mailStatus,
                trim(mailTo, 255)
            ));

            String finalMailStatus = mailStatus;
            String mailError = null;
            if ("pending".equals(mailStatus) && id != null) {
                if (!bypassCooldown) {
                    mailCooldownCache.put(fingerprint, System.currentTimeMillis());
                }
                String subject = buildMailSubject(event);
                String html = buildMailHtml(id, event, stackTrace);
                List<String> errors = new ArrayList<>();
                for (String to : recipients) {
                    try {
                        mailNotifyService.sendHtml(to, subject, html);
                    } catch (Exception ex) {
                        errors.add(to + ": " + StrUtil.blankToDefault(ex.getMessage(), ex.getClass().getSimpleName()));
                    }
                }
                if (errors.isEmpty()) {
                    finalMailStatus = "sent";
                } else {
                    finalMailStatus = "failed";
                    mailError = trim(String.join("; ", errors), 500);
                }
                final String statusToSave = finalMailStatus;
                final String errToSave = mailError;
                independent(() -> jdbc.update(
                    "UPDATE base_sys_error_log SET mail_status=?, mail_error=? WHERE id=?",
                    statusToSave, errToSave, id
                ));
            }
            return Map.of(
                "id", id == null ? 0L : id,
                "mailStatus", finalMailStatus,
                "mailTo", mailTo,
                "mailError", mailError == null ? "" : mailError
            );
        } catch (Throwable ignored) {
            // 绝不再向外抛异常或打 log.error，防止死循环
            return Map.of("id", 0L, "mailStatus", "failed", "mailError", ignored.getMessage() == null ? "" : ignored.getMessage());
        } finally {
            HANDLING.remove();
        }
    }

    public Map<String, Object> page(Map<String, Object> form) {
        int page = number(form.get("page"), 1);
        int size = number(form.get("size"), 20);
        if (page < 1 || size < 1 || size > 100) {
            throw new HpwtopException("分页参数无效", 400);
        }
        StringBuilder where = new StringBuilder(" WHERE true");
        List<Object> args = new ArrayList<>();

        filter(where, args, form, "mail_status", "mailStatus",
            Set.of("pending", "sent", "failed", "throttled", "skipped"));
        filter(where, args, form, "source", "source",
            Set.of("http", "logback", "test"));

        Object resolvedVal = form.get("resolved");
        if (resolvedVal != null && !resolvedVal.toString().isBlank()) {
            where.append(" AND resolved=?");
            args.add(Boolean.parseBoolean(resolvedVal.toString()));
        }

        String keyword = Objects.toString(form.get("keyWord"), "").trim();
        if (keyword.length() > 255) {
            throw new HpwtopException("搜索内容过长", 400);
        }
        if (!keyword.isBlank()) {
            where.append(" AND ("
                + "position(lower(?) in lower(exception_class))>0"
                + " OR position(lower(?) in lower(error_message))>0"
                + " OR position(lower(?) in lower(logger_name))>0"
                + " OR position(lower(?) in lower(coalesce(request_uri,'')))>0"
                + ")");
            args.addAll(Collections.nCopies(4, keyword));
        }

        Long total = jdbc.queryForObject("SELECT count(*) FROM base_sys_error_log" + where, Long.class, args.toArray());
        args.add(size);
        args.add((long) (page - 1) * size);
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT id,app_env,source,logger_name,thread_name,exception_class,error_message,"
                + "request_method,request_uri,client_ip,user_id,user_name,fingerprint,"
                + "mail_status,mail_to,mail_error,resolved,created_at "
                + "FROM base_sys_error_log" + where + " ORDER BY id DESC LIMIT ? OFFSET ?",
            args.toArray()
        );
        return Map.of(
            "list", rows,
            "pagination", Map.of("page", page, "size", size, "total", total == null ? 0L : total)
        );
    }

    public Map<String, Object> info(Long id) {
        if (id == null || id <= 0) {
            throw new HpwtopException("异常记录 ID 无效", 400);
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT * FROM base_sys_error_log WHERE id=?", id
        );
        if (rows.isEmpty()) {
            throw new HpwtopException("异常记录不存在", 404);
        }
        return rows.get(0);
    }

    public void resolve(List<Long> ids, boolean resolved) {
        if (ids == null || ids.isEmpty()) {
            throw new HpwtopException("请选择异常记录", 400);
        }
        String placeholders = String.join(",", Collections.nCopies(ids.size(), "?"));
        List<Object> args = new ArrayList<>();
        args.add(resolved);
        args.addAll(ids);
        jdbc.update("UPDATE base_sys_error_log SET resolved=? WHERE id IN (" + placeholders + ")", args.toArray());
    }

    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new HpwtopException("请选择要删除的异常记录", 400);
        }
        String placeholders = String.join(",", Collections.nCopies(ids.size(), "?"));
        jdbc.update("DELETE FROM base_sys_error_log WHERE id IN (" + placeholders + ")", ids.toArray());
    }

    public void clear() {
        jdbc.update("DELETE FROM base_sys_error_log");
    }

    private List<String> resolveRecipients() {
        String raw = StrUtil.isNotBlank(props.getToAddress())
            ? props.getToAddress()
            : springMailUsername;
        if (StrUtil.isBlank(raw)) {
            return List.of();
        }
        return Arrays.stream(raw.split("[,;\\s]+"))
            .map(String::trim)
            .filter(s -> !s.isBlank() && s.contains("@"))
            .distinct()
            .toList();
    }

    private String buildMailSubject(ErrorEvent event) {
        String appName = StrUtil.blankToDefault(mailProperties.getFromName(), "拾账记");
        String shortEx = event.exceptionClass();
        if (StrUtil.isNotBlank(shortEx) && shortEx.contains(".")) {
            shortEx = shortEx.substring(shortEx.lastIndexOf('.') + 1);
        }
        String summary = StrUtil.isNotBlank(shortEx) ? shortEx : trim(event.errorMessage(), 40);
        return String.format("【%s-异常告警】【%s】%s", appName, activeProfile, StrUtil.blankToDefault(summary, "系统报错"));
    }

    private String buildMailHtml(Long id, ErrorEvent event, String stackTrace) {
        String appName = StrUtil.blankToDefault(mailProperties.getFromName(), "拾账记");
        String timeStr = OffsetDateTime.now().format(TIME_FMT);
        String reqLine = StrUtil.isNotBlank(event.requestUri())
            ? HtmlUtils.htmlEscape(StrUtil.nullToEmpty(event.requestMethod()) + " " + event.requestUri())
            : "-";
        String userLine = event.userId() != null
            ? HtmlUtils.htmlEscape(StrUtil.blankToDefault(event.userName(), "-") + " (ID: " + event.userId() + ")")
            : "-";
        String stackHtml = StrUtil.isNotBlank(stackTrace)
            ? HtmlUtils.htmlEscape(trim(stackTrace, 3500))
            : "（无堆栈信息）";

        return """
            <div style="font-family:-apple-system,BlinkMacSystemFont,'PingFang SC','Microsoft YaHei',sans-serif;max-width:720px;margin:0 auto;padding:20px;border:1px solid #fecaca;border-radius:10px;background:#fff;color:#1f2937;">
              <h2 style="margin:0 0 14px;font-size:18px;color:#dc2626;">%s · 后端异常告警 (#%d)</h2>
              <table style="width:100%%;border-collapse:collapse;font-size:13px;margin-bottom:16px;">
                <tr><td style="padding:6px 10px;background:#fef2f2;width:110px;font-weight:600;">运行环境</td><td style="padding:6px 10px;border-bottom:1px solid #f3f4f6;">%s</td></tr>
                <tr><td style="padding:6px 10px;background:#fef2f2;font-weight:600;">发生时间</td><td style="padding:6px 10px;border-bottom:1px solid #f3f4f6;">%s</td></tr>
                <tr><td style="padding:6px 10px;background:#fef2f2;font-weight:600;">异常类型</td><td style="padding:6px 10px;border-bottom:1px solid #f3f4f6;color:#dc2626;font-weight:600;">%s</td></tr>
                <tr><td style="padding:6px 10px;background:#fef2f2;font-weight:600;">错误信息</td><td style="padding:6px 10px;border-bottom:1px solid #f3f4f6;">%s</td></tr>
                <tr><td style="padding:6px 10px;background:#fef2f2;font-weight:600;">请求接口</td><td style="padding:6px 10px;border-bottom:1px solid #f3f4f6;">%s</td></tr>
                <tr><td style="padding:6px 10px;background:#fef2f2;font-weight:600;">触发用户</td><td style="padding:6px 10px;border-bottom:1px solid #f3f4f6;">%s</td></tr>
                <tr><td style="padding:6px 10px;background:#fef2f2;font-weight:600;">Logger</td><td style="padding:6px 10px;border-bottom:1px solid #f3f4f6;">%s</td></tr>
              </table>
              <div style="font-size:13px;font-weight:600;margin-bottom:6px;">异常堆栈：</div>
              <pre style="margin:0;padding:12px;background:#111827;color:#f9fafb;border-radius:6px;font-size:12px;line-height:1.5;overflow-x:auto;white-space:pre-wrap;word-break:break-all;">%s</pre>
            </div>
            """.formatted(
                HtmlUtils.htmlEscape(appName),
                id,
                HtmlUtils.htmlEscape(StrUtil.blankToDefault(activeProfile, "local")),
                timeStr,
                HtmlUtils.htmlEscape(StrUtil.blankToDefault(event.exceptionClass(), "-")),
                HtmlUtils.htmlEscape(StrUtil.blankToDefault(event.errorMessage(), "-")),
                reqLine,
                userLine,
                HtmlUtils.htmlEscape(StrUtil.blankToDefault(event.loggerName(), "-")),
                stackHtml
            );
    }

    private void attachLogbackAppender() {
        ILoggerFactory factory = LoggerFactory.getILoggerFactory();
        if (!(factory instanceof LoggerContext context)) {
            return;
        }
        Logger root = context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        if (root.getAppender(APPENDER_NAME) != null) {
            root.detachAppender(APPENDER_NAME);
        }
        this.appender = new ErrorLogbackAppender(this);
        this.appender.setContext(context);
        this.appender.start();
        root.addAppender(this.appender);
    }

    private void detachLogbackAppender() {
        ILoggerFactory factory = LoggerFactory.getILoggerFactory();
        if (factory instanceof LoggerContext context) {
            Logger root = context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
            root.detachAppender(APPENDER_NAME);
        }
        if (this.appender != null) {
            this.appender.stop();
        }
    }

    private void ensureTableExists() {
        try {
            jdbc.execute("""
                CREATE TABLE IF NOT EXISTS public.base_sys_error_log (
                    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
                    app_env VARCHAR(32) NOT NULL DEFAULT 'local',
                    source VARCHAR(32) NOT NULL DEFAULT 'logback',
                    logger_name VARCHAR(255) NOT NULL DEFAULT '',
                    thread_name VARCHAR(128) NOT NULL DEFAULT '',
                    exception_class VARCHAR(255) NOT NULL DEFAULT '',
                    error_message TEXT NOT NULL DEFAULT '',
                    stack_trace TEXT NOT NULL DEFAULT '',
                    request_method VARCHAR(16),
                    request_uri VARCHAR(500),
                    client_ip VARCHAR(64),
                    user_id BIGINT,
                    user_name VARCHAR(64),
                    fingerprint VARCHAR(64) NOT NULL DEFAULT '',
                    mail_status VARCHAR(16) NOT NULL DEFAULT 'skipped',
                    mail_to VARCHAR(255),
                    mail_error VARCHAR(500),
                    resolved BOOLEAN NOT NULL DEFAULT false,
                    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
                )
                """);
            jdbc.execute("CREATE INDEX IF NOT EXISTS idx_error_log_created_at ON public.base_sys_error_log(created_at DESC)");
            jdbc.execute("CREATE INDEX IF NOT EXISTS idx_error_log_mail_status_time ON public.base_sys_error_log(mail_status, created_at DESC)");
            jdbc.execute("CREATE INDEX IF NOT EXISTS idx_error_log_fingerprint_time ON public.base_sys_error_log(fingerprint, created_at DESC)");
            jdbc.execute("CREATE INDEX IF NOT EXISTS idx_error_log_resolved_time ON public.base_sys_error_log(resolved, created_at DESC)");
        } catch (Exception ignored) {
        }
    }

    private void ensureMenuExists() {
        try {
            jdbc.execute("""
                DO $$ DECLARE root_id BIGINT; monitor_id BIGINT; page_id BIGINT; view_perm_id BIGINT; manage_perm_id BIGINT; BEGIN
                 PERFORM pg_advisory_xact_lock(hashtext('base_sys_error_log_menu'));
                 SELECT id INTO root_id FROM base_sys_menu WHERE name='系统管理' AND type=0 ORDER BY id LIMIT 1;
                 IF root_id IS NULL THEN
                  INSERT INTO base_sys_menu(name,type,order_num,is_show,keep_alive,create_time,update_time)
                  VALUES('系统管理',0,0,true,true,now(),now()) RETURNING id INTO root_id;
                 END IF;
                 SELECT id INTO monitor_id FROM base_sys_menu WHERE name='监控管理' AND parent_id=root_id AND type=0 ORDER BY id LIMIT 1;
                 IF monitor_id IS NULL THEN
                  INSERT INTO base_sys_menu(parent_id,name,type,icon,order_num,is_show,keep_alive,create_time,update_time)
                  VALUES(root_id,'监控管理',0,'icon-monitor',9,true,true,now(),now()) RETURNING id INTO monitor_id;
                 END IF;
                 SELECT id INTO page_id FROM base_sys_menu WHERE router='/sys/error-log' AND type=1 ORDER BY id LIMIT 1;
                 IF page_id IS NULL THEN
                  INSERT INTO base_sys_menu(parent_id,name,router,view_path,type,icon,order_num,is_show,keep_alive,create_time,update_time)
                  VALUES(monitor_id,'异常管理','/sys/error-log','modules/base/views/error-log.vue',1,'icon-log',3,true,true,now(),now()) RETURNING id INTO page_id;
                 END IF;
                 SELECT id INTO view_perm_id FROM base_sys_menu WHERE parent_id=page_id AND perms='base:sys:errorLog:page,base:sys:errorLog:info' LIMIT 1;
                 IF view_perm_id IS NULL THEN
                  INSERT INTO base_sys_menu(parent_id,name,perms,type,order_num,is_show,keep_alive,create_time,update_time)
                  VALUES(page_id,'查看','base:sys:errorLog:page,base:sys:errorLog:info',2,0,true,false,now(),now()) RETURNING id INTO view_perm_id;
                 END IF;
                 SELECT id INTO manage_perm_id FROM base_sys_menu WHERE parent_id=page_id AND perms='base:sys:errorLog:resolve,base:sys:errorLog:delete,base:sys:errorLog:clear,base:sys:errorLog:test' LIMIT 1;
                 IF manage_perm_id IS NULL THEN
                  INSERT INTO base_sys_menu(parent_id,name,perms,type,order_num,is_show,keep_alive,create_time,update_time)
                  VALUES(page_id,'管理','base:sys:errorLog:resolve,base:sys:errorLog:delete,base:sys:errorLog:clear,base:sys:errorLog:test',2,1,true,false,now(),now()) RETURNING id INTO manage_perm_id;
                 END IF;
                 INSERT INTO base_sys_role_menu(role_id,menu_id,create_time,update_time)
                 SELECT roles.role_id,menus.menu_id,now(),now() FROM (
                  SELECT DISTINCT rm.role_id FROM base_sys_role_menu rm JOIN base_sys_menu m ON m.id=rm.menu_id
                   WHERE m.router='/sys/log' OR position('base:sys:log:page' in coalesce(m.perms,''))>0
                  UNION SELECT id FROM base_sys_role WHERE label='SUPER_ADMIN'
                 ) roles CROSS JOIN (VALUES(root_id),(monitor_id),(page_id),(view_perm_id),(manage_perm_id)) menus(menu_id)
                 WHERE NOT EXISTS(SELECT 1 FROM base_sys_role_menu rm WHERE rm.role_id=roles.role_id AND rm.menu_id=menus.menu_id);
                END $$;
                """);
        } catch (Exception ignored) {
        }
    }

    private <T> T independent(Supplier<T> action) {
        var tx = new TransactionTemplate(new DataSourceTransactionManager(Objects.requireNonNull(jdbc.getDataSource())));
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return tx.execute(status -> action.get());
    }

    private void filter(StringBuilder where, List<Object> args, Map<String, Object> form,
        String column, String paramKey, Set<String> allowed) {
        String value = Objects.toString(form.get(paramKey), "").trim();
        if (value.isBlank()) {
            return;
        }
        if (!allowed.contains(value)) {
            throw new HpwtopException("筛选条件无效", 400);
        }
        where.append(" AND ").append(column).append("=?");
        args.add(value);
    }

    private int number(Object value, int fallback) {
        try {
            return value == null ? fallback : Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            throw new HpwtopException("分页参数无效", 400);
        }
    }

    private String trim(String value, int limit) {
        if (value == null) {
            return null;
        }
        return value.length() <= limit ? value : value.substring(0, limit);
    }
}
