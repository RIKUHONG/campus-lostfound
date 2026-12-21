package com.lostfound.project.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 感谢评价提交（归还完成后，每方向每单仅一次）
 */
@Data
public class ThanksCreateRequest {

    @NotNull(message = "认领申请不能为空")
    private Long claimId;

    @NotBlank(message = "感谢内容不能为空")
    @Size(max = 500, message = "感谢内容不超过 500 字")
    private String content;

    @NotNull(message = "请选择星级评分")
    @Min(value = 1, message = "评分范围 1-5 星")
    @Max(value = 5, message = "评分范围 1-5 星")
    private Integer rating;
}
