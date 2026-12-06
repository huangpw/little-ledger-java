package com.hpwtop.modules.ledger.model.entity;

import com.hpwtop.core.mybatis.handler.Fastjson2TypeHandler;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

@Data
@Ignore // PostgreSQL 脚本维护外键、部分索引、约束和触发器。
@Table(value = "ledger_wish_ai_record", comment = "心愿清单-AI识物记录表")
public class LedgerWishAiRecordEntity {
    /** 登录用户域：ADMIN或APP，与userId一起区分真实归属。 */
    private String userType;

    /** 主键ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 所属用户ID。 */
    private Long userId;
    /** 所属账本ID。 */
    private Long ledgerId;

    /** 上传的物品图片URL列表（JSONB数组）。 */
    @Column(typeHandler = Fastjson2TypeHandler.class)
    private List<String> imageUrls;
    /** 上传图片张数。 */
    private Integer imageCount;

    /** 识别出的商品/心愿名称。 */
    private String recognizedName;
    /** 识别出的参考金额。 */
    private BigDecimal recognizedAmount;
    /** 币种代码。 */
    private String currencyCode;
    /** 识别出的心愿分类编码。 */
    private String recognizedCategory;

    /** 识别出的心愿标签列表（JSONB数组，可多选）。 */
    @Column(typeHandler = Fastjson2TypeHandler.class)
    private List<String> recognizedTags;
    /** 识别出的品牌。 */
    private String brand;
    /** 识别出的型号或规格。 */
    private String modelSpec;
    /** 识别出的综合备注信息。 */
    private String recognizedRemark;
    /** 识别置信度（0~1）。 */
    private BigDecimal confidence;

    /** 识别状态（0=识别中，1=成功，2=失败）。 */
    private Integer recognizeStatus;
    /** 使用的视觉模型名称。 */
    private String modelName;

    /** AI原始返回JSON。 */
    @Column(typeHandler = Fastjson2TypeHandler.class)
    private LinkedHashMap<String, Object> rawResponse;
    /** 识别失败错误信息。 */
    private String errorMsg;
    /** 识别耗时（毫秒）。 */
    private Integer costMs;
    /** 消耗总Token数。 */
    private Integer totalTokens;

    /** 是否已采纳添加到心愿清单。 */
    private Boolean isAdopted;
    /** 关联生成的心愿ID。 */
    private Long wishId;

    /** 逻辑删除标记（true 表示已删除）。 */
    private Boolean isDeleted;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最后更新时间。 */
    private OffsetDateTime updatedAt;

    /** 关联心愿名称（关联查询返回，不持久化）。 */
    @Column(ignore = true)
    private String wishName;
    /** 关联心愿状态（1=想要，2=对比中，3=进行中，4=已存满，5=已圆梦，6=已取消）。 */
    @Column(ignore = true)
    private Integer wishStatus;

    /** 所属账本简称（非持久化字段，按 ledgerId 回填）。 */
    @Column(ignore = true)
    private String ledgerShortName;
}
