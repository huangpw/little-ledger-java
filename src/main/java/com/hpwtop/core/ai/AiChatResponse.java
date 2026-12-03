package com.hpwtop.core.ai;

import java.util.Map;
import lombok.Builder;
import lombok.Data;

/**
 * 通用 AI 对话/识别响应结果
 */
@Data
@Builder
public class AiChatResponse {
    /**
     * 实际调用的模型提供方
     */
    private String provider;

    /**
     * 实际调用的模型名称
     */
    private String model;

    /**
     * 模型输出文本内容
     */
    private String content;

    /**
     * 输入 Token 数
     */
    private Integer promptTokens;

    /**
     * 输出 Token 数
     */
    private Integer completionTokens;

    /**
     * 总 Token 数
     */
    private Integer totalTokens;

    /**
     * 本次调用耗时（毫秒）
     */
    private Integer costMs;

    /**
     * 原始响应 JSON
     */
    private Map<String, Object> rawResponse;
}
