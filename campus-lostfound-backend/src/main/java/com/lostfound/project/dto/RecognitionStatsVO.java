package com.lostfound.project.dto;

import lombok.Data;

import java.util.List;

/**
 * AI 识别调用统计（与 ai_recognition 表真实数据一致，口径恒为全量记录）
 */
@Data
public class RecognitionStatsVO {

    private Long totalCount;

    private Long successCount;

    private Long failedCount;

    /** 成功率（百分比，一位小数） */
    private Double successRate;

    /** 平均耗时（毫秒，仅成功记录） */
    private Long avgDurationMs;

    private Long todayCount;

    /** 近 7 日逐日调用（含成功率；无记录日期补 0） */
    private List<TrendPoint> trend;

    @Data
    public static class TrendPoint {

        /** MM-dd */
        private String date;

        private Long total;

        private Long success;
    }
}
