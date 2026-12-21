package com.lostfound.project.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 匹配记录前端视图（match_record 解析后的 JSON 字段 + 对方信息摘要卡片）
 * SSE result 事件逐条推送、"我的匹配"列表行共用同一结构，保证两处呈现一致
 */
@Data
public class MatchRecordVO {

    private Long id;

    private Long foundItemId;

    private Long lostItemId;

    /** 匹配总分 0-100 */
    private Integer totalScore;

    /** 四维得分（category/time/location/feature，0-100） */
    private Map<String, Integer> dimensionScores;

    /** 各维度依据（引用双方真实字段） */
    private Map<String, String> reasons;

    /** 疑点列表（特征冲突需线下核验项） */
    private List<String> doubts;

    private Integer status;

    private String statusLabel;

    private String model;

    /** 分析耗时（毫秒） */
    private Integer duration;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime analyzeTime;

    /** 打分失败原因（status=待分析时有值，可重试） */
    private String errorMsg;

    /** 对方信息摘要卡片（锚点为招领时是寻物启事，反之是招领信息） */
    private MatchItemSummary counterpart;
}
