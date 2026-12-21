package com.lostfound.project.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * AI 辅助比对建议（claim.ai_advice JSON 结构）
 * 仅供人工审核参考，失败时 available=false 且前端展示"AI 比对暂不可用"，不阻塞人工审核
 */
@Data
public class ClaimAiAdvice {

    public static final String ADVICE_PASS = "倾向通过";
    public static final String ADVICE_REJECT = "倾向拒绝";
    public static final String ADVICE_MANUAL = "需人工核验";

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 建议：倾向通过 / 倾向拒绝 / 需人工核验 */
    private String advice;

    /** 建议把握度 0-100 */
    private Integer confidence;

    /** 一句依据（必须引用双方真实字段内容） */
    private String reason;

    /** 本次是否可用有效建议（false 时前端显示不可用提示） */
    private Boolean available;

    /** 不可用原因提示（仅 available=false 时有值） */
    private String message;

    /** 生成模型 */
    private String model;

    /** 生成时间（yyyy-MM-dd HH:mm:ss） */
    private String generateTime;

    public static ClaimAiAdvice of(JsonNode node) {
        ClaimAiAdvice advice = new ClaimAiAdvice();
        if (node == null || !node.isObject()) {
            return null;
        }
        advice.setAdvice(normalize(node.path("advice").asText(null)));
        advice.setConfidence(clamp(node.path("confidence").asInt(-1)));
        advice.setReason(text(node, "reason"));
        advice.setModel(text(node, "model"));
        advice.setGenerateTime(text(node, "generateTime"));
        // 落库数据必然来自一次成功生成
        advice.setAvailable(advice.getAdvice() != null);
        return advice;
    }

    public static ClaimAiAdvice unavailable(String message) {
        ClaimAiAdvice advice = new ClaimAiAdvice();
        advice.setAvailable(false);
        advice.setMessage(message);
        return advice;
    }

    /** 生成成功落库结构（不含 available/message 等运行态字段） */
    public ClaimAiAdvice forStore() {
        ClaimAiAdvice stored = new ClaimAiAdvice();
        stored.setAdvice(advice);
        stored.setConfidence(confidence);
        stored.setReason(reason);
        stored.setModel(model);
        stored.setGenerateTime(LocalDateTime.now().format(TIME_FORMAT));
        return stored;
    }

    /** 模型输出归一：无法识别的建议值一律降级为"需人工核验" */
    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim();
        if (value.contains("通过") && !value.contains("拒绝")) {
            return ADVICE_PASS;
        }
        if (value.contains("拒绝")) {
            return ADVICE_REJECT;
        }
        return ADVICE_MANUAL;
    }

    private static Integer clamp(int value) {
        if (value < 0) {
            return null;
        }
        return Math.min(value, 100);
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || !value.isValueNode()) {
            return null;
        }
        String text = value.asText();
        return text.isBlank() ? null : text.trim();
    }
}
