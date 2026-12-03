package com.hpwtop.core.ai;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.TypeReference;
import com.hpwtop.core.config.AiProperties;
import com.hpwtop.core.exception.HpwtopException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * OpenAI 协议兼容的 AI 模型客户端（支持 DeepSeek 及其他兼容接口）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OpenAiCompatibleAiClient implements AiModelClient {
    private static final MediaType JSON_MEDIA_TYPE = MediaType.get("application/json; charset=utf-8");

    private final AiProperties aiProperties;

    @Override
    public AiChatResponse chat(AiChatRequest request) {
        if (request == null) {
            throw new HpwtopException("AI 请求参数不能为空", 400);
        }
        String providerName = aiProperties.resolveProviderName(request.getProvider());
        AiProperties.ProviderConfig config = aiProperties.resolveProvider(providerName);
        if (config == null || !StringUtils.hasText(config.getBaseUrl()) || !StringUtils.hasText(config.getApiKey())) {
            throw new HpwtopException("AI 模型提供方 [" + providerName + "] 未配置 base-url 或 api-key", 500);
        }

        String model = StringUtils.hasText(request.getModel()) ? request.getModel().strip() : config.getModel();
        if (!StringUtils.hasText(model)) {
            throw new HpwtopException("AI 模型提供方 [" + providerName + "] 未配置 model", 500);
        }

        List<Map<String, Object>> messages = buildMessages(request);
        if (messages.isEmpty()) {
            throw new HpwtopException("AI 提示词内容不能为空", 400);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("messages", messages);
        if (request.getTemperature() != null) {
            payload.put("temperature", request.getTemperature());
        }
        if (request.getMaxTokens() != null && request.getMaxTokens() > 0) {
            payload.put("max_tokens", request.getMaxTokens());
        }
        if (Boolean.TRUE.equals(request.getJsonObjectMode())) {
            payload.put("response_format", Map.of("type", "json_object"));
        }

        String endpoint = buildChatCompletionsUrl(config.getBaseUrl());
        int timeout = config.getTimeoutSeconds() > 0 ? config.getTimeoutSeconds() : 60;
        OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(timeout, TimeUnit.SECONDS)
            .readTimeout(timeout, TimeUnit.SECONDS)
            .writeTimeout(timeout, TimeUnit.SECONDS)
            .build();

        Request httpRequest = new Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer " + config.getApiKey().strip())
            .header("Content-Type", "application/json")
            .post(RequestBody.create(JSON.toJSONString(payload), JSON_MEDIA_TYPE))
            .build();

        long startMs = System.currentTimeMillis();
        try (Response response = client.newCall(httpRequest).execute()) {
            int costMs = (int) Math.min(Integer.MAX_VALUE, System.currentTimeMillis() - startMs);
            ResponseBody responseBody = response.body();
            String bodyText = responseBody != null ? responseBody.string() : "";
            if (!response.isSuccessful()) {
                log.error("AI 模型调用失败 provider={}, model={}, status={}, body={}",
                    providerName, model, response.code(), bodyText);
                throw new HpwtopException("AI 模型调用失败（HTTP " + response.code() + "）：" + extractErrorMessage(bodyText), 502);
            }
            return parseResponse(providerName, model, bodyText, costMs);
        } catch (IOException e) {
            log.error("AI 模型网络调用异常 provider={}, model={}", providerName, model, e);
            throw new HpwtopException("AI 模型调用网络异常：" + e.getMessage(), 502);
        }
    }

    private List<Map<String, Object>> buildMessages(AiChatRequest request) {
        List<Map<String, Object>> messages = new ArrayList<>();
        if (StringUtils.hasText(request.getSystemPrompt())) {
            messages.add(Map.of("role", "system", "content", request.getSystemPrompt().strip()));
        }
        List<String> images = request.getImageUrls();
        boolean hasImages = images != null && images.stream().anyMatch(StringUtils::hasText);
        if (hasImages) {
            List<Map<String, Object>> parts = new ArrayList<>();
            if (StringUtils.hasText(request.getUserPrompt())) {
                parts.add(Map.of("type", "text", "text", request.getUserPrompt().strip()));
            }
            for (String url : images) {
                if (StringUtils.hasText(url)) {
                    parts.add(Map.of("type", "image_url", "image_url", Map.of("url", url.strip())));
                }
            }
            messages.add(Map.of("role", "user", "content", parts));
        } else if (StringUtils.hasText(request.getUserPrompt())) {
            messages.add(Map.of("role", "user", "content", request.getUserPrompt().strip()));
        }
        return messages;
    }

    private String buildChatCompletionsUrl(String baseUrl) {
        String trimmed = baseUrl.strip();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.endsWith("/chat/completions")) {
            return trimmed;
        }
        return trimmed + "/chat/completions";
    }

    private AiChatResponse parseResponse(String providerName, String defaultModel, String bodyText, int costMs) {
        JSONObject root = JSON.parseObject(bodyText);
        if (root == null) {
            throw new HpwtopException("AI 模型返回内容为空", 502);
        }
        String actualModel = StringUtils.hasText(root.getString("model")) ? root.getString("model") : defaultModel;
        String content = "";
        JSONArray choices = root.getJSONArray("choices");
        if (choices != null && !choices.isEmpty()) {
            JSONObject first = choices.getJSONObject(0);
            if (first != null && first.getJSONObject("message") != null) {
                content = first.getJSONObject("message").getString("content");
                if (content == null) {
                    content = "";
                }
            }
        }
        JSONObject usage = root.getJSONObject("usage");
        Integer promptTokens = usage != null ? usage.getInteger("prompt_tokens") : null;
        Integer completionTokens = usage != null ? usage.getInteger("completion_tokens") : null;
        Integer totalTokens = usage != null ? usage.getInteger("total_tokens") : null;

        Map<String, Object> rawMap = JSON.parseObject(bodyText, new TypeReference<>() {
        });
        return AiChatResponse.builder()
            .provider(providerName)
            .model(actualModel)
            .content(content)
            .promptTokens(promptTokens)
            .completionTokens(completionTokens)
            .totalTokens(totalTokens)
            .costMs(costMs)
            .rawResponse(rawMap)
            .build();
    }

    private String extractErrorMessage(String bodyText) {
        if (!StringUtils.hasText(bodyText)) {
            return "空响应";
        }
        try {
            JSONObject root = JSON.parseObject(bodyText);
            if (root != null && root.getJSONObject("error") != null) {
                String msg = root.getJSONObject("error").getString("message");
                if (StringUtils.hasText(msg)) {
                    return msg;
                }
            }
        } catch (Exception ignored) {
        }
        return bodyText.length() > 200 ? bodyText.substring(0, 200) : bodyText;
    }
}
