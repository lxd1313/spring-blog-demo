package com.bit.springblogdemo.config;

import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * AI 写作助手配置属性（OpenAI 兼容协议）
 */
@Data
@Component
@ConfigurationProperties(prefix = "ai")
public class AiProperties {

    private boolean enabled = true;

    private String baseUrl = "https://open.bigmodel.cn/api/paas/v4";

    @ToString.Exclude
    private String apiKey = "";

    private String model = "glm-4-flash";

    private int timeoutSeconds = 60;

    private int dailyLimitPerUser = 60;

    public boolean isConfigured() {
        return enabled && StringUtils.hasText(apiKey) && StringUtils.hasText(baseUrl) && StringUtils.hasText(model);
    }

    public String resolveChatCompletionsUrl() {
        String base = baseUrl == null ? "" : baseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        if (base.endsWith("/chat/completions")) {
            return base;
        }
        return base + "/chat/completions";
    }
}
