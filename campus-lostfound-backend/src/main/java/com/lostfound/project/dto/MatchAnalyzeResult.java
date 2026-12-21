package com.lostfound.project.dto;

import com.lostfound.project.entity.MatchRecord;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 一次匹配分析的汇总结果（初筛 → 逐对打分 → 落库后返回）
 */
@Data
public class MatchAnalyzeResult {

    /** 锚点类型：found-以招领找寻物 / lost-以寻物找招领 */
    private String anchorType;

    /** 锚点信息 ID */
    private Long anchorId;

    /** 规则初筛候选数 */
    private int candidateCount;

    /** 复用库中已完成记录的对数（未再调模型） */
    private int reusedCount;

    /** 本次实际调用模型打分的对数（含失败） */
    private int scoredCount;

    /** 全部候选对的匹配记录（按粗排顺序，失败对含 error_msg） */
    private List<MatchRecord> records = new ArrayList<>();
}
