package com.example.contentagent.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

/**
 * 兼容 OpenAI Chat Completions 协议的轻量客户端。
 * 默认关闭；关闭、超时或解析失败时返回 Optional.empty()，由调用方走确定性模板降级。
 */
@Component
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);

    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final int timeoutSeconds;
    private final HttpClient httpClient;

    public LlmClient(ObjectMapper objectMapper,
                     @Value("${agent.llm.enabled:false}") boolean enabled,
                     @Value("${agent.llm.base-url:https://api.openai.com/v1}") String baseUrl,
                     @Value("${agent.llm.api-key:}") String apiKey,
                     @Value("${agent.llm.model:gpt-4o-mini}") String model,
                     @Value("${agent.llm.timeout-seconds:4}") int timeoutSeconds) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.model = model;
        this.timeoutSeconds = timeoutSeconds;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.max(1, timeoutSeconds)))
                .build();
    }

    public boolean isEnabled() {
        return enabled && apiKey != null && !apiKey.isBlank();
    }

    public Optional<String> chat(String systemPrompt, String userPrompt) {
        if (!isEnabled()) {
            return Optional.empty();
        }
        try {
            ObjectNode body = objectMapper.createObjectNode();
            body.put("model", model);
            ArrayNode messages = body.putArray("messages");
            ObjectNode system = messages.addObject();
            system.put("role", "system");
            system.put("content", systemPrompt);
            ObjectNode user = messages.addObject();
            user.put("role", "user");
            user.put("content", userPrompt);
            body.put("temperature", 0.2);
            body.put("max_tokens", 300);

            String url = baseUrl.endsWith("/") ? baseUrl + "chat/completions" : baseUrl + "/chat/completions";
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(Math.max(1, timeoutSeconds)))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(body), StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("LLM 调用失败，状态码 {}，降级为模板话术", response.statusCode());
                return Optional.empty();
            }
            JsonNode root = objectMapper.readTree(response.body());
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            content = clean(content);
            if (content.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(content);
        } catch (Exception e) {
            log.warn("LLM 调用异常，降级为模板话术: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private String clean(String content) {
        String text = content == null ? "" : content.trim();
        if (text.length() >= 2) {
            char first = text.charAt(0);
            char last = text.charAt(text.length() - 1);
            boolean paired = (first == '“' && last == '”') || (first == '"' && last == '"')
                    || (first == '「' && last == '」');
            if (paired) {
                text = text.substring(1, text.length() - 1).trim();
            }
        }
        return text;
    }
}