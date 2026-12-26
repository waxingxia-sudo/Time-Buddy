package com.timesbuddy.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.timesbuddy.common.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * 大模型客户端（OpenAI 兼容协议，默认 DeepSeek）。
 * API Key 只从配置/环境变量读取，超时 30 秒；输出必须经 JSON 校验后才能使用。
 */
@Component
public class LlmClient {

    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    @Value("${app.deepseek.api-key:}")
    private String apiKey;

    @Value("${app.deepseek.model:deepseek-chat}")
    private String model;

    public LlmClient(ObjectMapper objectMapper,
                     @Value("${app.deepseek.base-url:https://api.deepseek.com}") String baseUrl) {
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(30000);
        this.restClient = RestClient.builder().requestFactory(factory).baseUrl(baseUrl).build();
    }

    public boolean available() {
        return apiKey != null && !apiKey.isBlank();
    }

    public String chat(String systemPrompt, String userPrompt, boolean jsonMode) {
        if (!available()) {
            throw new BusinessException("大模型服务未配置（缺少 DEEPSEEK_API_KEY），AI 功能暂不可用");
        }
        Map<String, Object> message = Map.of("role", "user", "content", userPrompt);
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("model", model);
        body.put("messages", List.of(Map.of("role", "system", "content", systemPrompt), message));
        body.put("stream", false);
        body.put("temperature", 0.7);
        if (jsonMode) {
            body.put("response_format", Map.of("type", "json_object"));
        }
        try {
            Map<String, Object> resp = restClient.post()
                    .uri("/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            return extractContent(resp);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("大模型调用失败：" + e.getMessage());
        }
    }

    /** 要求模型输出 JSON 并解析为 Map；解析失败抛业务异常，绝不静默使用脏数据 */
    @SuppressWarnings("unchecked")
    public Map<String, Object> chatJson(String systemPrompt, String userPrompt) {
        String content = chat(systemPrompt, userPrompt, true);
        String cleaned = stripFences(content);
        try {
            return objectMapper.readValue(cleaned, Map.class);
        } catch (Exception e) {
            throw new BusinessException("模型输出不是合法 JSON，已按安全规则拒绝该结果");
        }
    }

    @SuppressWarnings("unchecked")
    private String extractContent(Map<String, Object> resp) {
        if (resp == null) {
            throw new BusinessException("大模型返回为空");
        }
        List<Map<String, Object>> choices = (List<Map<String, Object>>) resp.get("choices");
        if (choices == null || choices.isEmpty()) {
            throw new BusinessException("大模型返回缺少 choices");
        }
        Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
        Object content = message == null ? null : message.get("content");
        if (content == null || content.toString().isBlank()) {
            throw new BusinessException("大模型返回内容为空");
        }
        return content.toString();
    }

    private String stripFences(String content) {
        String s = content.trim();
        if (s.startsWith("```")) {
            int first = s.indexOf('\n');
            if (first > 0) {
                s = s.substring(first + 1);
            }
            if (s.endsWith("```")) {
                s = s.substring(0, s.length() - 3);
            }
        }
        return s.trim();
    }
}
