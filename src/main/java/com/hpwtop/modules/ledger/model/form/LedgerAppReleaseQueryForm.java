package com.hpwtop.modules.ledger.model.form;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class LedgerAppReleaseQueryForm {
    @Schema(description = "平台编码")
    private String platform;
    @Schema(description = "状态：1=已发布，0=草稿/下架")
    private Integer status;
    @Schema(description = "仅看最新版")
    private Boolean isLatest;
    @Schema(description = "关键字（版本号/文件名/更新日志/备注）")
    private String keyWord;
    @Schema(description = "页码")
    private Integer page;
    @Schema(description = "每页条数")
    private Integer size;
    @Schema(description = "排序字段")
    private String order;
    @Schema(description = "排序方向")
    private String sort;
}
