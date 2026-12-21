package com.lostfound.project.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 视觉多模态模型配置（project.ai.vision）
 * 与对话模型（spring.ai.openai）彻底分开，仅由 VisionService 使用
 */
@Data
@Component
@ConfigurationProperties(prefix = "project.ai.vision")
public class VisionProperties {

    /** OpenAI 兼容服务基地址（如 https://api.siliconflow.cn），实际请求 {base-url}/v1/chat/completions */
    private String baseUrl = "https://api.siliconflow.cn";

    /** 视觉模型 API Key */
    private String apiKey = "";

    /** 视觉模型名称 */
    private String model = "Qwen/Qwen3.6-35B-A3B";

    /** 采样温度 */
    private Double temperature = 0.5;

    /** 单次识别超时（毫秒），同时作为 RestTemplate 读超时 */
    private Integer timeoutMs = 60000;

    /** 最大生成 token 数 */
    private Integer maxTokens = 2000;

    public String completionsUrl() {
        String base = StringUtils.hasText(baseUrl) ? baseUrl.trim() : "";
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/v1/chat/completions";
    }

    public boolean isConfigured() {
        return StringUtils.hasText(baseUrl) && StringUtils.hasText(apiKey) && StringUtils.hasText(model);
    }
}
