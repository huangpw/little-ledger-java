package com.hpwtop.modules.ledger.model.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

@Data
@Ignore // PostgreSQL 脚本维护部分唯一索引、约束和触发器。
@Table(value = "ledger_ai_prompt", comment = "AI提示词管理表")
public class LedgerAiPromptEntity {
    /** 主键 ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 场景唯一编码（如 bill_ocr / wish_item_recognize）。 */
    private String promptCode;
    /** 提示词名称。 */
    private String promptName;
    /** 指定模型名称（空则走默认）。 */
    private String modelName;
    /** 系统提示词（System Prompt）。 */
    private String systemPrompt;
    /** 用户提示词模板（User Prompt）。 */
    private String userPrompt;
    /** 模型温度参数（0.00~2.00）。 */
    private BigDecimal temperature;
    /** 状态（1=启用，0=停用）。 */
    private Integer status;
    /** 备注说明。 */
    private String remark;
    /** 逻辑删除。 */
    private Boolean isDeleted;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最后更新时间。 */
    private OffsetDateTime updatedAt;
}
