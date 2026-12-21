package com.lostfound.project.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 视觉识别请求体（POST /ai/vision/recognize）
 */
@Data
public class VisionRecognizeRequest {

    /** 图片地址：本地上传相对路径（/uploads/...）或公网 http(s) 直链 */
    @NotBlank(message = "请提供要识别的图片地址")
    private String fileUrl;

    /** 业务类型（found-拾获招领, lost-寻物启事, depot-台账入库），默认 found */
    private String bizType = "found";
}
