package com.lostfound.project.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 逐维打分结果（模型输出 JSON 容错解析后承载）
 * 解析失败不抛异常，以 success=false + errorMsg 返回，不影响其他候选对比
 */
@Data
public class MatchScoreResult {

    /** 四个评分维度（与 match_record.dimension_scores 的键一致） */
    public static final List<String> DIMENSIONS = List.of("category", "time", "location", "feature");

    private boolean success;

    /** 匹配总分 0-100 */
    private Integer totalScore;

    /** 四维得分（键同 DIMENSIONS，值 0-100） */
    private Map<String, Integer> scores;

    /** 各维度一句依据（引用双方真实字段） */
    private Map<String, String> reasons;

    /** 疑点列表（特征冲突需线下核验项） */
    private List<String> doubts;

    /** 打分模型名 */
    private String model;

    /** 本次打分耗时（毫秒，含重试） */
    private int durationMs;

    /** 失败原因留痕 */
    private String errorMsg;

    /**
     * 从模型输出的 JSON 节点容错构建：逐字段读取，越界分数 clamp 到 0-100；
     * totalScore 缺失但维度分有效时按维度均分兜底；总分与维度全缺失视为解析失败
     */
    public static MatchScoreResult of(JsonNode node, String model, int durationMs) {
        MatchScoreResult result = new MatchScoreResult();
        result.setModel(model);
        result.setDurationMs(durationMs);
        if (node == null || !node.isObject()) {
            result.setErrorMsg("模型未输出可解析的 JSON");
            return result;
        }

        Map<String, Integer> scores = new LinkedHashMap<>();
        Map<String, String> reasons = new LinkedHashMap<>();
        for (String dim : DIMENSIONS) {
            JsonNode scoreNode = node.path("scores").path(dim);
            if (scoreNode.isNumber()) {
                scores.put(dim, clamp(scoreNode.asInt()));
            }
            JsonNode reasonNode = node.path("reasons").path(dim);
            if (reasonNode.isValueNode() && !reasonNode.asText().isBlank()) {
                reasons.put(dim, reasonNode.asText().trim());
            }
        }

        Integer total = null;
        JsonNode totalNode = node.path("totalScore");
        if (totalNode.isNumber()) {
            total = clamp(totalNode.asInt());
        } else if (!scores.isEmpty()) {
            total = clamp(scores.values().stream().mapToInt(Integer::intValue).sum() / scores.size());
        }
        if (total == null && scores.isEmpty()) {
            result.setErrorMsg("模型输出缺少 totalScore 与维度分数");
            return result;
        }

        List<String> doubts = new ArrayList<>();
        JsonNode doubtsNode = node.path("doubts");
        if (doubtsNode.isArray()) {
            doubtsNode.forEach(item -> {
                if (item.isValueNode() && !item.asText().isBlank()) {
                    doubts.add(item.asText().trim());
                }
            });
        } else if (doubtsNode.isValueNode() && !doubtsNode.asText().isBlank()) {
            for (String part : doubtsNode.asText().split("[；;]")) {
                if (!part.isBlank()) {
                    doubts.add(part.trim());
                }
            }
        }

        result.setSuccess(true);
        result.setTotalScore(total);
        result.setScores(scores);
        result.setReasons(reasons);
        result.setDoubts(doubts);
        return result;
    }

    public static MatchScoreResult failed(String model, int durationMs, String errorMsg) {
        MatchScoreResult result = new MatchScoreResult();
        result.setModel(model);
        result.setDurationMs(durationMs);
        result.setErrorMsg(errorMsg);
        return result;
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }
}
