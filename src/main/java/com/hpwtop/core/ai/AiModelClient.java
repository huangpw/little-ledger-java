package com.hpwtop.core.ai;

/**
 * AI 模型调用客户端接口
 */
public interface AiModelClient {
    /**
     * 发起一次对话补全请求
     */
    AiChatResponse chat(AiChatRequest request);
}
