package com.ec.platform.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class AiTextService {

    private static final String MERCHANT_SYSTEM_PROMPT =
            "你是一家轻食小店的经营助手。请用简洁、具体、可执行的中文回答，不编造数据。";

    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final String apiKey;
    private final String baseUrl;
    private final String model;
    private final HttpClient httpClient;

    public AiTextService(ObjectMapper objectMapper,
                         @Value("${ec.ai.enabled:false}") boolean enabled,
                         @Value("${ec.ai.base-url:https://api.deepseek.com}") String baseUrl,
                         @Value("${ec.ai.api-key:}") String apiKey,
                         @Value("${ec.ai.model:deepseek-chat}") String model) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.apiKey = apiKey;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.model = model;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public boolean available() {
        return enabled && apiKey != null && !apiKey.isBlank();
    }

    public AiTextResult generate(String prompt, String fallback) {
        return generate(MERCHANT_SYSTEM_PROMPT, prompt, fallback);
    }

    public AiTextResult generate(String systemPrompt, String prompt, String fallback) {
        if (!available()) {
            return new AiTextResult(fallback, false);
        }
        try {
            Map<String, Object> body = Map.of(
                    "model", model,
                    "temperature", 0.4,
                    "max_tokens", 600,
                    "messages", List.of(
                            Map.of("role", "system", "content", systemPrompt),
                            Map.of("role", "user", "content", prompt)
                    )
            );
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/chat/completions"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                log.warn("AI text request failed with status {}", response.statusCode());
                return new AiTextResult(fallback, false);
            }
            JsonNode root = objectMapper.readTree(response.body());
            String text = root.path("choices").path(0).path("message").path("content").asText("");
            if (text.isBlank()) {
                return new AiTextResult(fallback, false);
            }
            return new AiTextResult(text.trim(), true);
        } catch (Exception ex) {
            log.warn("AI text request failed: {}", ex.getMessage());
            return new AiTextResult(fallback, false);
        }
    }

    public record AiTextResult(String text, boolean generated) {
    }
}
