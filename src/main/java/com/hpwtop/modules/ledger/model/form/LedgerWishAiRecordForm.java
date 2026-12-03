package com.hpwtop.modules.ledger.model.form;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import lombok.Data;

@Data
public class LedgerWishAiRecordForm {
    /** 主键ID。 */
    private Long id;
    /** 所属用户ID。 */
    private Long userId;
    /** 所属账本ID。 */
    private Long ledgerId;

    /** 上传的物品图片URL列表（JSONB数组）。 */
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
}
