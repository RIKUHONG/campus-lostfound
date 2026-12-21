package com.lostfound.project.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 仲裁动作请求：award 强制判定归属（targetClaimId 必填）/ close 关闭双方；说明必填
 */
@Data
public class ArbitrationActionRequest {

    /** award / close */
    @NotBlank(message = "仲裁动作不能为空")
    private String action;

    /** 判定归属的目标认领单ID（award 必填，须为同一招领物品的申请） */
    private Long targetClaimId;

    /** 仲裁说明（2-200 字，写入留痕并通知双方） */
    @NotBlank(message = "仲裁说明必填")
    private String reason;
}
