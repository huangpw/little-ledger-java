package com.hpwtop.modules.base.controller.admin.sys;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.notify.record.NotifySendRecordService;
import com.hpwtop.core.request.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/** 仅提供发送记录查询，由系统菜单权限控制访问。 */
@Tag(name="发送记录")
@HpwtopRestController(value="/admin/base/sys/sendRecord", api={"page"})
@RequiredArgsConstructor
public class AdminBaseSysSendRecordController {
    private final NotifySendRecordService records;
    @Operation(summary="分页查询短信和邮件发送记录")
    @PostMapping("/page")
    public R<Map<String,Object>> page(@RequestBody(required=false) Map<String,Object> form) {
        return R.ok(records.page(form==null?Map.of():form));
    }
}
