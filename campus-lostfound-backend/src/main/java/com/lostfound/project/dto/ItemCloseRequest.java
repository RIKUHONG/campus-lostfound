package com.lostfound.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 主动关闭请求（拾获招领/寻物启事共用，原因必填）
 */
@Data
public class ItemCloseRequest {

    @NotBlank(message = "请填写关闭原因")
    @Size(min = 2, max = 200, message = "关闭原因需为 2-200 字")
    private String reason;
}
