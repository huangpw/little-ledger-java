package com.hpwtop.modules.ledger.model.entity;

import com.hpwtop.core.mybatis.handler.Fastjson2TypeHandler;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

@Data
@Ignore // PostgreSQL 脚本维护外键、部分索引、约束和触发器。
@Table(value = "ledger_record_ai_log", comment = "记账管理-AI识图记账记录表")
public class LedgerRecordAiLogEntity {
    /** 登录用户域：ADMIN或APP，与userId一起区分真实归属。 */
    private String userType;

    /** 主键ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 所属用户ID。 */
    private Long userId;
    /** 所属账本ID。 */
    private Long ledgerId;

    /** 上传的小票或账单图片URL。 */
    private String imageUrl;

    /** 识别出的收支方向（1=支出，2=收入）。 */
    private Integer direction;
    /** 识别出的账单金额；未识别时为 null，保存正式流水时必须大于 0。 */
    private BigDecimal recognizedAmount;
    /** 币种代码。 */
    private String currencyCode;
    /** 识别出的分类名称。 */
    private String recognizedCategoryName;
    /** 自动匹配到的分类ID。 */
    private Long matchedCategoryId;
    /** 识别出的支付方式/账户名。 */
    private String recognizedAccountName;
    /** 自动匹配到的账户ID。 */
    private Long matchedAccountId;
    /** 识别出的账单日期。 */
    private LocalDate recognizedDate;
    /** 识别出的精确交易时间。 */
    private OffsetDateTime recognizedTime;
    /** 是否计入月度总收支；null 表示保存流水时沿用分类配置。 */
    private Boolean includeInTotal;
    /** 识别出的商家名称。 */
    private String merchantName;
    /** 识别出的备注摘要。 */
    private String recognizedRemark;
    /** 识别置信度（0~1）。 */
    private BigDecimal confidence;

    /** 识别状态（0=识别中，1=成功，2=失败）。 */
    private Integer recognizeStatus;
    /** 视觉模型名称。 */
    private String modelName;

    /** AI原始返回JSON。 */
    @Column(typeHandler = Fastjson2TypeHandler.class)
    private LinkedHashMap<String, Object> rawResponse;
    /** 失败错误信息。 */
    private String errorMsg;
    /** 识别耗时（毫秒）。 */
    private Integer costMs;
    /** 消耗总Token数。 */
    private Integer totalTokens;

    /** 是否已保存为正式记账流水，由保存记账操作维护。 */
    private Boolean isAdopted;
    /** 保存记账后关联的正式流水 ID，由保存记账操作回填。 */
    private Long recordId;

    /** 逻辑删除标记（true 表示已删除）。 */
    private Boolean isDeleted;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最后更新时间。 */
    private OffsetDateTime updatedAt;

    /** 匹配到的系统分类名称（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String matchedCategoryName;
    /** 匹配到的资金账户名称（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String matchedAccountName;
    /** 匹配账户主题色（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String matchedAccountThemeColor;

    /** 所属账本简称（非持久化字段，按 ledgerId 回填）。 */
    @Column(ignore = true)
    private String ledgerShortName;
}
