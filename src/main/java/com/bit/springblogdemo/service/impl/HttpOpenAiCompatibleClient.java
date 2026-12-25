package com.bit.springblogdemo.service.impl;

import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.config.AiProperties;
import com.bit.springblogdemo.service.OpenAiCompatibleClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * 基于 Java 21 原生 HttpClient 的 OpenAI 兼容协议客户端
 *
 * <p>兼容智谱（BigModel）、硅基流动、魔搭、阿里云百炼、DeepSeek、Ollama 等标准 /chat/completions 接口。</p>
 */
@Slf4j
@Component
public class HttpOpenAiCompatibleClient implements OpenAiCompatibleClient {

    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired
    public HttpOpenAiCompatibleClient(AiProperties aiProperties, ObjectMapper objectMapper) {
        this.aiProperties = aiProperties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    @Override
    public String chat(List<Map<String, String>> messages, double temperature, boolean jsonMode) {
        ensureConfigured();
        String payload = buildPayload(messages, temperature, false, jsonMode);
        HttpRequest request = buildHttpRequest(payload);

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw buildUpstreamException(response.statusCode(), response.body());
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            if (contentNode.isMissingNode() || contentNode.isNull()) {
                throw new BlogException("AI 模型返回内容为空，请稍后重试");
            }
            return contentNode.asText();
        } catch (BlogException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BlogException("AI 请求被中断，请重试");
        } catch (Exception e) {
            log.warn("调用 AI 同步接口失败: {}", e.getMessage());
            throw new BlogException("连接 AI 服务失败，请检查网络或配置后重试");
        }
    }

    @Override
    public void streamChat(
            List<Map<String, String>> messages,
            double temperature,
            Consumer<String> onDelta,
            BooleanSupplier cancelled) {
        ensureConfigured();
        String payload = buildPayload(messages, temperature, true, false);
        HttpRequest request = buildHttpRequest(payload);

        try {
            HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                String errBody;
                try (InputStream in = response.body()) {
                    errBody = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
                throw buildUpstreamException(response.statusCode(), errBody);
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (cancelled != null && cancelled.getAsBoolean()) {
                        break;
                    }
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || !trimmed.startsWith("data:")) {
                        continue;
                    }
                    String data = trimmed.substring(5).trim();
                    if ("[DONE]".equals(data)) {
                        break;
                    }
                    JsonNode chunk = objectMapper.readTree(data);
                    JsonNode delta = chunk.path("choices").path(0).path("delta").path("content");
                    if (!delta.isMissingNode() && !delta.isNull()) {
                        String text = delta.asText();
                        if (!text.isEmpty() && onDelta != null) {
                            onDelta.accept(text);
                        }
                    }
                }
            }
        } catch (BlogException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BlogException("AI 流式生成被中断");
        } catch (IOException e) {
            if (cancelled != null && cancelled.getAsBoolean()) {
                return;
            }
            log.warn("调用 AI 流式接口异常: {}", e.getMessage());
            throw new BlogException("AI 流式连接中断，请稍后重试");
        } catch (Exception e) {
            log.warn("调用 AI 流式接口失败: {}", e.getMessage());
            throw new BlogException("AI 服务响应异常，请稍后重试");
        }
    }

    private void ensureConfigured() {
        if (!aiProperties.isConfigured()) {
            throw new BlogException("AI 写作助手尚未配置 API Key，请先配置 AI_API_KEY 或 application-local.yaml");
        }
    }

    private String buildPayload(List<Map<String, String>> messages, double temperature, boolean stream, boolean jsonMode) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", aiProperties.getModel().trim());
        body.put("messages", messages);
        body.put("temperature", temperature);
        body.put("stream", stream);
        if (jsonMode) {
            body.put("response_format", Map.of("type", "json_object"));
        }
        return objectMapper.writeValueAsString(body);
    }

    private HttpRequest buildHttpRequest(String payload) {
        int timeoutSec = Math.max(10, aiProperties.getTimeoutSeconds());
        return HttpRequest.newBuilder()
                .uri(URI.create(aiProperties.resolveChatCompletionsUrl()))
                .timeout(Duration.ofSeconds(timeoutSec))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + aiProperties.getApiKey().trim())
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();
    }

    private BlogException buildUpstreamException(int status, String body) {
        String upstreamMsg = "";
        try {
            if (body != null && !body.isBlank()) {
                JsonNode errNode = objectMapper.readTree(body).path("error").path("message");
                if (!errNode.isMissingNode() && !errNode.isNull()) {
                    upstreamMsg = errNode.asText();
                }
            }
        } catch (Exception ignored) {
            // 忽略非 JSON 错误体
        }
        log.warn("AI 上游接口返回 HTTP {}: {}", status, upstreamMsg);
        if (status == 401 || status == 403) {
            return new BlogException("AI API Key 无效或无权访问当前模型，请检查密钥配置");
        }
        if (status == 429) {
            return new BlogException("AI 模型当前并发或配额受限，请稍候几秒再试");
        }
        return new BlogException(upstreamMsg.isBlank()
                ? ("AI 服务暂时不可用（HTTP " + status + "）")
                : ("AI 服务调用失败：" + upstreamMsg));
    }
}
