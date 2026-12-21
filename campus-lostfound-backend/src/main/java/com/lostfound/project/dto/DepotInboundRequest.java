package com.lostfound.project.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 实物入库登记请求
 * staff 从登录态获取；ai_features 为拍照识别结果快照（结构化录入，非原始 JSON 文本）
 */
@Data
public class DepotInboundRequest {

    @NotBlank(message = "物品名称不能为空")
    @Size(max = 100, message = "物品名称不能超过 100 字")
    private String itemName;

    @NotNull(message = "请选择物品分类")
    private Long categoryId;

    @Size(max = 9, message = "最多上传 9 张照片")
    private List<String> images;

    private VisionResult aiFeatures;

    @NotBlank(message = "请填写保管位置")
    @Size(max = 50, message = "保管位置不能超过 50 字")
    private String storageLocation;

    @NotNull(message = "请选择拾获时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime pickupTime;

    @NotNull(message = "请选择拾获地点")
    private Long locationId;

    @Size(max = 200, message = "地点补充说明不能超过 200 字")
    private String locationDetail;

    @NotBlank(message = "详细描述不能为空")
    @Size(max = 2000, message = "详细描述不能超过 2000 字")
    private String description;

    /** 招领标题（可空，默认取物品名称） */
    @Size(max = 50, message = "标题不能超过 50 字")
    private String title;

    @Size(max = 500, message = "备注不能超过 500 字")
    private String remark;
}
