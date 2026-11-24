package org.example.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.example.config.AiProperties;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class DeepSeekChatClient {
    private final RestClient client;
    private final AiProperties properties;
    private final ObjectMapper objectMapper;

    public DeepSeekChatClient(RestClient aiRestClient, AiProperties properties, ObjectMapper objectMapper) {
        this.client = aiRestClient;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public String complete(String prompt) {
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            throw new IllegalStateException("未配置 DEEPSEEK_API_KEY");
        }
        byte[] body = client.post()
                .uri("/chat/completions")
                .header("Authorization", "Bearer " + properties.getApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "model", properties.getModel(),
                        "messages", List.of(
                                Map.of("role", "system", "content", "你是一名严谨的中国基础教育教师助手。"),
                                Map.of("role", "user", "content", prompt)),
                        "temperature", 0.4))
                .retrieve()
                .body(byte[].class);
        if (body == null) throw new IllegalStateException("DeepSeek 接口没有返回结果");
        try {
            // 按 UTF-8 解析，避免接口未声明 charset 时中文乱码
            JsonNode root = objectMapper.readTree(new String(body, StandardCharsets.UTF_8));
            return root.path("choices").path(0).path("message").path("content").asText();
        } catch (IOException exception) {
            throw new IllegalStateException("DeepSeek 返回内容无法解析");
        }
    }
}
