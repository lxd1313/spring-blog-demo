package com.bit.springblogdemo.service;

import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * OpenAI 兼容协议大模型客户端抽象（支持同步与 SSE 流式调用）
 */
public interface OpenAiCompatibleClient {

    /**
     * 同步补全，返回完整助手文本
     */
    String chat(List<Map<String, String>> messages, double temperature, boolean jsonMode);

    /**
     * 流式补全，每收到一段增量文本立即回调 onDelta；cancelled 返回 true 时提前中止读取
     */
    void streamChat(
            List<Map<String, String>> messages,
            double temperature,
            Consumer<String> onDelta,
            BooleanSupplier cancelled
    );
}
