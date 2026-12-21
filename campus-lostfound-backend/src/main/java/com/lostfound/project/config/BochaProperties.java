package com.lostfound.project.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Bocha 联网搜索配置（project.ai.bocha）
 * AI 寻物助手兜底能力：站内语料未命中且问题属常识类（补办/挂失等）时联网补充资料
 */
@Data
@Component
@ConfigurationProperties(prefix = "project.ai.bocha")
public class BochaProperties {

    /** Bocha Web Search 接口地址（完整 URL） */
    private String baseUrl = "https://api.bochaai.com/v1/web-search";

    /** API Key */
    private String apiKey = "";

    /** 单次搜索超时（毫秒） */
    private Integer timeoutMs = 30000;

    /** 是否启用（false 时跳过联网兜底，仅用站内语料回答） */
    private boolean enabled = true;

    /** 每次返回的结果条数 */
    private Integer count = 5;

    public boolean isConfigured() {
        return enabled && StringUtils.hasText(baseUrl) && StringUtils.hasText(apiKey);
    }
}
