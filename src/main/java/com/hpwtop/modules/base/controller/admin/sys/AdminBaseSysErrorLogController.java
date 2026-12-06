package com.hpwtop.modules.base.controller.admin.sys;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.error.ErrorMonitorService;
import com.hpwtop.core.request.R;
import com.hpwtop.core.security.jwt.JwtUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 异常管理控制器：提供后端异常日志分页查询、堆栈详情、处理标记、清理与测试告警触发。
 */
@Tag(name = "异常管理", description = "后端异常日志监听与邮件告警管理")
@HpwtopRestController(value = "/admin/base/sys/errorLog", api = {"page", "info", "delete"})
@RequiredArgsConstructor
public class AdminBaseSysErrorLogController {

    private final ErrorMonitorService errorMonitorService;

    @Operation(summary = "分页查询异常日志")
    @PostMapping("/page")
    public R<Map<String, Object>> page(@RequestBody(required = false) Map<String, Object> form) {
        return R.ok(errorMonitorService.page(form == null ? Map.of() : form));
    }

    @Operation(summary = "查看异常日志详情（含完整堆栈）")
    @GetMapping("/info")
    public R<Map<String, Object>> info(@RequestParam("id") Long id) {
        return R.ok(errorMonitorService.info(id));
    }

    @Operation(summary = "标记异常已处理/未处理")
    @PostMapping("/resolve")
    public R<Void> resolve(@RequestBody Map<String, Object> body) {
        List<Long> ids = parseIds(body.get("ids"));
        boolean resolved = body.get("resolved") == null || Boolean.parseBoolean(body.get("resolved").toString());
        errorMonitorService.resolve(ids, resolved);
        return R.ok();
    }

    @Operation(summary = "批量删除异常日志")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody Map<String, Object> body) {
        errorMonitorService.delete(parseIds(body.get("ids")));
        return R.ok();
    }

    @Operation(summary = "清空异常日志")
    @PostMapping("/clear")
    public R<Void> clear() {
        errorMonitorService.clear();
        return R.ok();
    }

    @Operation(summary = "发送测试异常告警（验证入库与邮件通知）")
    @PostMapping("/test")
    public R<Map<String, Object>> test(HttpServletRequest request) {
        Long userId = null;
        String userName = null;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof JwtUser jwtUser) {
            userId = jwtUser.getUserId();
            userName = jwtUser.getUsername();
        }
        return R.ok(errorMonitorService.triggerTestAlert(userId, userName, request.getRemoteAddr()));
    }

    private List<Long> parseIds(Object raw) {
        List<Long> result = new ArrayList<>();
        if (raw instanceof Iterable<?> iterable) {
            for (Object item : iterable) {
                if (item != null) {
                    result.add(Long.parseLong(item.toString()));
                }
            }
        } else if (raw != null && !raw.toString().isBlank()) {
            for (String token : raw.toString().split(",")) {
                if (!token.isBlank()) {
                    result.add(Long.parseLong(token.trim()));
                }
            }
        }
        return result;
    }
}
