package com.lostfound.project.service;

import com.lostfound.project.entity.MatchRecord;

/**
 * 匹配分析过程回调（SSE 分阶段推送 / 异步自动匹配均基于此挂接）
 * 与链路 B 的 SSE 协议对应：retrieve → compare(进度) → result(逐条) → done
 */
public interface MatchProgressListener {

    /** 无操作实例（不关心过程时使用） */
    MatchProgressListener NOOP = new MatchProgressListener() {
    };

    String STAGE_RETRIEVE = "retrieve";
    String STAGE_COMPARE = "compare";
    String STAGE_DONE = "done";

    /**
     * 阶段变化（stage 取值见常量；done 阶段 message 附汇总）
     */
    default void onStage(String stage, String message) {
    }

    /**
     * 初筛完成（candidateCount 为粗排后进入 AI 比对的候选数，0 表示暂无候选）
     */
    default void onRetrieved(int candidateCount) {
    }

    /**
     * 单对比对进度（current 从 1 开始；复用库中记录同样推进）
     */
    default void onCompareProgress(int current, int total) {
    }

    /**
     * 单对结果就绪（含 AI 打分成功与失败两种，失败记录 status 停留在待分析并带 error_msg）
     */
    default void onRecord(MatchRecord record) {
    }
}
