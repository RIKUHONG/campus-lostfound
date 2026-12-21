package com.lostfound.project.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 视觉识别响应：结构化结果 + 分类字典映射后的 categoryId（映射失败为 null，由用户手选）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VisionRecognizeResponse {

    /** 映射后的分类 ID（仅启用分类；无法映射时为 null） */
    private Long categoryId;

    /** 识别耗时（毫秒） */
    private Integer durationMs;

    /** 结构化识别结果 */
    private VisionResult result;
}
