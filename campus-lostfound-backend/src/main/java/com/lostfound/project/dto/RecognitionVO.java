package com.lostfound.project.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 识别记录行（管理端统计页）：原图缩略 / 模型 / 耗时 / 状态 + 发起人
 */
@Data
public class RecognitionVO {

    private Long id;

    private Long userId;

    private String nickname;

    private String bizType;

    private String bizTypeLabel;

    private String imageUrl;

    private String model;

    /** 解析后结构化结果（chips 化展示，失败记录为 null） */
    private VisionResult parsed;

    /** 识别耗时（毫秒） */
    private Integer durationMs;

    /** success / failed */
    private String status;

    /** 失败原因（成功为 null） */
    private String errorMsg;

    private LocalDateTime createTime;
}
