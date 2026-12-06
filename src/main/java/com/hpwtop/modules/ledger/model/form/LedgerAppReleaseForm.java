package com.hpwtop.modules.ledger.model.form;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class LedgerAppReleaseForm {
    @Schema(description = "主键 ID，修改时必填")
    private Long id;
    @Schema(description = "应用名称")
    private String appName;
    @Schema(description = "版本号（如 1.0.1）")
    private String version;
    @Schema(description = "数字构建号")
    private Integer versionCode;
    @Schema(description = "平台编码：windows-x64 / macos-arm64 / macos-x64 / ios / android")
    private String platform;
    @Schema(description = "平台展示名称")
    private String platformName;
    @Schema(description = "适用设备说明")
    private String platformDesc;
    @Schema(description = "安装包格式")
    private String packageFormat;
    @Schema(description = "原始安装包文件名")
    private String fileName;
    @Schema(description = "文件大小（字节）")
    private Long fileSize;
    @Schema(description = "文件大小展示文本")
    private String fileSizeText;
    @Schema(description = "安装包下载地址")
    private String downloadUrl;
    @Schema(description = "SHA-256 校验值")
    private String sha256;
    @Schema(description = "更新日志（按行分隔）")
    private String releaseNotes;
    @Schema(description = "发布日期（YYYY-MM-DD）")
    private String releaseDate;
    @Schema(description = "是否强制升级")
    private Boolean isForce;
    @Schema(description = "是否设为该平台当前推荐最新版")
    private Boolean isLatest;
    @Schema(description = "状态：1=已发布，0=草稿/下架")
    private Integer status;
    @Schema(description = "备注")
    private String remark;
}
