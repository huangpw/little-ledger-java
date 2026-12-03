package com.hpwtop.core.ai;

import java.math.BigDecimal;
import java.util.List;
import lombok.Builder;
import lombok.Data;

/**
 * 通用 AI 对话/识别请求参数
 */
@Data
@Builder
public class AiChatRequest {
    /**
     * 模型提供方（为空时使用 hpwtop.ai.default-provider，默认 deepseek）
     */
    private String provider;

    /**
     * 模型名称（为空时使用提供方默认 model）
     */
    private String model;

    /**
     * 系统提示词
     */
    private String systemPrompt;

    /**
     * 用户提示词
     */
    private String userPrompt;

    /**
     * 可选图片 URL 列表（多模态视觉模型使用）
     */
    private List<String> imageUrls;

    /**
     * 采样温度（如 0.20）
     */
    private BigDecimal temperature;

    /**
     * 最大输出 Token 数
     */
    private Integer maxTokens;

    /**
     * 是否要求返回 JSON 对象（OpenAI response_format=json_object）
     */
    private Boolean jsonObjectMode;
}
