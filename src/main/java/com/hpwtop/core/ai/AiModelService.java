package com.hpwtop.core.ai;

import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 统一 AI 模型调用服务
 */
@Service
@RequiredArgsConstructor
public class AiModelService {
    private final AiModelClient aiModelClient;

    public AiChatResponse chat(AiChatRequest request) {
        return aiModelClient.chat(request);
    }

    public AiChatResponse chat(String systemPrompt, String userPrompt) {
        return aiModelClient.chat(AiChatRequest.builder()
            .systemPrompt(systemPrompt)
            .userPrompt(userPrompt)
            .build());
    }

    public AiChatResponse chatJson(String systemPrompt, String userPrompt, BigDecimal temperature) {
        return aiModelClient.chat(AiChatRequest.builder()
            .systemPrompt(systemPrompt)
            .userPrompt(userPrompt)
            .temperature(temperature)
            .jsonObjectMode(true)
            .build());
    }

    public AiChatResponse chatWithImages(String systemPrompt, String userPrompt, List<String> imageUrls,
        BigDecimal temperature) {
        return aiModelClient.chat(AiChatRequest.builder()
            .systemPrompt(systemPrompt)
            .userPrompt(userPrompt)
            .imageUrls(imageUrls)
            .temperature(temperature)
            .build());
    }
}
