package com.lostfound.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 指南新增/编辑入参（管理端）
 */
@Data
public class GuideSaveRequest {

    @NotBlank(message = "请选择指南分类")
    @Pattern(regexp = "publish|claim|credential|overdue|material|other",
            message = "分类取值：publish/claim/credential/overdue/material/other")
    private String category;

    @NotBlank(message = "请填写问题标题")
    @Size(max = 200, message = "问题标题不超过 200 字")
    private String question;

    @NotBlank(message = "请填写答案内容")
    @Size(max = 10000, message = "答案内容不超过 10000 字")
    private String answer;

    /** 越小越靠前，空值由后端追加到分类末尾 */
    private Integer sortOrder;

    /** 1-上线 0-下线，空值默认上线 */
    private Integer status;
}
