package com.fdzcxy.jwc.academic.rag.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * DeepSeek / OpenAI 兼容大模型配置。
 *
 * <p>API Key 只从环境变量 LLM_API_KEY 读取，禁止写进代码、SQL 或 Git。
 * 未配置 Key 时自动走抽取式降级，不影响系统启动和演示。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "jwc.llm")
public class LlmProperties {

    private boolean enabled = true;
    private String baseUrl = "https://api.deepseek.com/v1";
    private String apiKey = "";
    private String model = "deepseek-chat";
    private double temperature = 0.2D;
    private int maxTokens = 800;
    private int timeoutSeconds = 30;

    public boolean available() {
        return enabled && apiKey != null && !apiKey.isBlank();
    }
}