package com.tickflow.order.rag;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tickflow.order.config.AiProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 基于 JDK 21 原生 HttpClient 的 DeepSeek 对话客户端（HTTP/1.1 + 空闲断连自动重试 1 次 + 低温度防幻觉）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeepSeekChatClient {

    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public boolean isConfigured() {
        return StrUtil.isNotBlank(aiProperties.getApiKey())
                && !"your_deepseek_api_key_here".equals(aiProperties.getApiKey().trim());
    }

    public String chat(String systemPrompt, String userPrompt) {
        String endpoint = StrUtil.removeSuffix(aiProperties.getBaseUrl().trim(), "/") + "/chat/completions";

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", aiProperties.getModel());
        // 退改签政策客服要求高确定性，采用低温度 0.1 抑制模型自由发散
        body.put("temperature", 0.1);
        body.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)
        ));

        try {
            String jsonPayload = objectMapper.writeValueAsString(body);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + aiProperties.getApiKey().trim())
                    .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                    .build();

            HttpResponse<String> response = sendWithRetryOnStaleConnection(request);
            if (response.statusCode() != 200) {
                log.error("DeepSeek 接口返回非 200：status={}, body={}", response.statusCode(), response.body());
                throw new IllegalStateException("大模型服务调用失败，HTTP 状态码：" + response.statusCode());
            }

            JsonNode root = objectMapper.readTree(response.body());
            return root.path("choices").path(0).path("message").path("content").asText("抱歉，客服暂时无法生成答复。");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("大模型请求被中断", e);
        } catch (Exception e) {
            log.error("调用 DeepSeek 异常", e);
            throw new IllegalStateException("智能客服调用异常：" + e.getMessage(), e);
        }
    }

    /**
     * 针对远端网关/代理主动掐断空闲 Keep-Alive 长连接导致的首次 IOException，透明重发 1 次建立新连接
     */
    private HttpResponse<String> sendWithRetryOnStaleConnection(HttpRequest request)
            throws IOException, InterruptedException {
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException firstEx) {
            log.warn("检测到 HTTP 空闲连接被远端关闭，正在自动新建连接重试 1 次：{}", firstEx.getMessage());
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}
