package com.hpwtop.modules.ledger.model.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.time.OffsetDateTime;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

/** 客户端多版本发布管理实体（Win / Mac / iOS / Android） */
@Data
@Ignore
@Table(value = "ledger_app_release", comment = "客户端多版本发布管理表")
public class LedgerAppReleaseEntity {
    /** 主键 ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 应用名称。 */
    private String appName;
    /** 版本号（SemVer，如 1.0.1）。 */
    private String version;
    /** 数字构建号（用于版本递增排序）。 */
    private Integer versionCode;
    /** 平台编码（windows-x64 / macos-arm64 / macos-x64 / ios / android）。 */
    private String platform;
    /** 平台展示名称。 */
    private String platformName;
    /** 适用设备/系统说明。 */
    private String platformDesc;
    /** 安装包格式（.exe / .msi / .dmg / .ipa / .apk）。 */
    private String packageFormat;
    /** 原始安装包文件名。 */
    private String fileName;
    /** 文件大小（字节）。 */
    private Long fileSize;
    /** 文件大小可读文本（如 18.6 MB）。 */
    private String fileSizeText;
    /** 安装包下载地址（COS/本地上传URL或外部商店链接）。 */
    private String downloadUrl;
    /** 安装包 SHA-256 校验值。 */
    private String sha256;
    /** 版本更新日志（按换行分隔多条）。 */
    private String releaseNotes;
    /** 发布日期（YYYY-MM-DD）。 */
    private String releaseDate;
    /** 是否强制升级。 */
    private Boolean isForce;
    /** 是否为该平台当前推荐最新版本。 */
    private Boolean isLatest;
    /** 发布状态（1=已发布，0=草稿/下架）。 */
    private Integer status;
    /** 累计下载次数。 */
    private Long downloadCount;
    /** 备注说明。 */
    private String remark;
    /** 逻辑删除标记。 */
    private Boolean isDeleted;
    /** 创建操作人 ID。 */
    private Long createdBy;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最后更新操作人 ID。 */
    private Long updatedBy;
    /** 最后更新时间。 */
    private OffsetDateTime updatedAt;
}
