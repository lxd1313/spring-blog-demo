package com.bit.springblogdemo;

import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.utils.AiRateLimiter;
import com.bit.springblogdemo.common.utils.JwtUtil;
import com.bit.springblogdemo.service.OpenAiCompatibleClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 写作台 AI 元数据填充与 SSE 流式写作助手集成测试（Mock 外部模型，保证离线稳定可重复）
 */
@SpringBootTest(properties = {
        "ai.enabled=true",
        "ai.api-key=test-dummy-key-only",
        "ai.model=glm-4-flash"
})
@AutoConfigureMockMvc
class AiWritingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AiRateLimiter aiRateLimiter;

    @MockitoBean
    private OpenAiCompatibleClient openAiClient;

    @BeforeEach
    void setUp() {
        aiRateLimiter.clear();
        Mockito.reset(openAiClient);
    }

    @Test
    void unauthenticatedRequestsMustBeRejected() throws Exception {
        mockMvc.perform(get("/ai/status"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/ai/suggest-meta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "测试标题",
                                "content", "这是一段用于测试鉴权的 Markdown 正文内容，长度超过十五字。"
                        ))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void statusAndMetaSuggestionAndStreamWriteFlow() throws Exception {
        String token = JwtUtil.generateToken(1, "zhangsan");

        // 1. 状态查询
        JsonNode statusRes = readJson(mockMvc.perform(get("/ai/status")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, statusRes.get("code").asInt());
        assertTrue(statusRes.get("data").get("available").asBoolean());
        assertEquals("glm-4-flash", statusRes.get("data").get("model").asText());

        // 2. 功能 1：一键生成摘要、分类、标签与候选标题（模拟带 Markdown 代码块包裹的 JSON 响应）
        when(openAiClient.chat(anyList(), anyDouble(), eq(true))).thenReturn("""
                ```json
                {
                  "summary": "本文介绍如何在 Spring Boot 4 中集成 OpenAI 兼容协议与 SSE 流式接口，构建写作台 AI 助手。",
                  "categoryId": 1,
                  "tags": ["Spring Boot", "#SSE", "AI 写作", "Spring Boot", "Java 21", "MyBatis-Plus", "多余超限标签"],
                  "titleSuggestions": [
                    "Spring Boot 4 实战：用虚拟线程与 SSE 打造写作台 AI 助手",
                    "零依赖接入 OpenAI 兼容大模型：博客 AI 写作架构实践",
                    "从润色到摘要生成：个人博客接入免费大模型 API 指南"
                  ]
                }
                ```
                """);

        JsonNode metaRes = readJson(mockMvc.perform(post("/ai/suggest-meta")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "博客接入 AI",
                                "content", "## 实现思路\n\n使用 Java 21 原生 HttpClient 与 SseEmitter 对接智谱 GLM-4-Flash，实现写作台流式润色与摘要提取。"
                        ))))
                .andExpect(status().isOk())
                .andReturn());

        assertEquals(200, metaRes.get("code").asInt());
        JsonNode meta = metaRes.get("data");
        assertEquals(1, meta.get("categoryId").asInt());
        assertEquals("后端架构", meta.get("categoryName").asText());
        assertTrue(meta.get("summary").asText().contains("Spring Boot 4"));
        // 验证去重、去掉前导 # 且封顶 5 个
        assertEquals(5, meta.get("tags").size());
        assertEquals("SSE", meta.get("tags").get(1).asText());
        assertEquals(3, meta.get("titleSuggestions").size());

        // 清空短窗口冷却，紧接验证功能 2：SSE 流式输出
        aiRateLimiter.clear();
        doAnswer(inv -> {
            @SuppressWarnings("unchecked")
            Consumer<String> onDelta = inv.getArgument(2);
            onDelta.accept("润色后的");
            onDelta.accept("第一段内容。");
            return null;
        }).when(openAiClient).streamChat(anyList(), anyDouble(), any(), any(BooleanSupplier.class));

        MvcResult asyncResult = mockMvc.perform(post("/ai/write/stream")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "action", "polish",
                                "title", "测试标题",
                                "selection", "这是需要润色的一段话。"
                        ))))
                .andExpect(request().asyncStarted())
                .andReturn();

        MvcResult sseResult = mockMvc.perform(asyncDispatch(asyncResult))
                .andExpect(status().isOk())
                .andReturn();

        String sseBody = sseResult.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(sseBody.contains("event:delta"), "应包含 delta 事件: " + sseBody);
        assertTrue(sseBody.contains("润色后的"), "应包含第一段流式文本: " + sseBody);
        assertTrue(sseBody.contains("第一段内容。"), "应包含第二段流式文本: " + sseBody);
        assertTrue(sseBody.contains("event:done"), "应包含 done 结束事件: " + sseBody);

        // 3. 非法 action 返回业务错误
        aiRateLimiter.clear();
        JsonNode badAction = readJson(mockMvc.perform(post("/ai/write/stream")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "action", "hack_system",
                                "selection", "测试"
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertNotEquals(200, badAction.get("code").asInt());
    }

    private JsonNode readJson(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(body);
    }
}
