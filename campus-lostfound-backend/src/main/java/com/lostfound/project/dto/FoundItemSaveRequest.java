package com.lostfound.project.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 拾获招领发布/编辑请求
 * user_id 一律由后端从登录态获取，ai_features 为视觉识别结果快照（结构化录入，非原始 JSON 文本）
 */
@Data
public class FoundItemSaveRequest {

    @NotBlank(message = "标题不能为空")
    @Size(max = 50, message = "标题不能超过 50 字")
    private String title;

    @NotNull(message = "请选择物品分类")
    private Long categoryId;

    @Size(max = 9, message = "最多上传 9 张照片")
    private List<String> images;

    private VisionResult aiFeatures;

    @NotBlank(message = "详细描述不能为空")
    @Size(max = 2000, message = "详细描述不能超过 2000 字")
    private String description;

    @NotNull(message = "请选择拾获时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime pickupTime;

    @NotNull(message = "请选择拾获地点")
    private Long locationId;

    @Size(max = 200, message = "地点补充说明不能超过 200 字")
    private String locationDetail;
}
