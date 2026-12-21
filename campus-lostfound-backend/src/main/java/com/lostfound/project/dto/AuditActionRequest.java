package com.lostfound.project.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 内容审核动作请求（招领/寻物共用）
 * action：pass-通过（0→上架）/ reject-驳回（0→关闭，理由必填）/ takedown-违规下架（已上架→关闭，理由必填）
 */
@Data
public class AuditActionRequest {

    @NotBlank(message = "审核动作不能为空")
    private String action;

    /** 驳回 / 下架原因（对应动作必填，2-200 字，service 校验） */
    private String reason;
}
