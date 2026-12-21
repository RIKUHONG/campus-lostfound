package com.lostfound.project.common;

import java.util.Map;

/**
 * 匹配记录状态机常量（match_record.status）
 * 0 待分析 → 1 已完成
 * 打分失败停留在 0 并记录 error_msg，可重试
 */
public final class MatchStatus {

    private MatchStatus() {
    }

    /** 待分析（尚未完成 AI 打分，或上次失败待重试） */
    public static final int PENDING = 0;
    /** 已完成（AI 打分成功，dimension_scores/reasons/doubts 已写入） */
    public static final int COMPLETED = 1;

    private static final Map<Integer, String> LABELS = Map.of(
            PENDING, "待分析",
            COMPLETED, "已完成"
    );

    /** 状态中文标签（未知状态返回原值字符串） */
    public static String label(int status) {
        return LABELS.getOrDefault(status, String.valueOf(status));
    }
}
