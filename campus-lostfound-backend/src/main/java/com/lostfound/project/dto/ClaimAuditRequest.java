package com.lostfound.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 认领审核请求（通过/拒绝均必填理由；证件卡类必须携带核验留痕）
 */
@Data
public class ClaimAuditRequest {

    /** 审核动作：pass-通过 / reject-拒绝 */
    @NotBlank(message = "审核动作不能为空")
    private String action;

    /** 审核理由（通过时的核验意见 / 拒绝原因，均必填） */
    @NotBlank(message = "请填写审核理由")
    @Size(min = 2, max = 200, message = "审核理由需 2-200 字")
    private String reason;

    /** 证件核验留痕（证件卡类必填：申请人报称学号/工号 + 姓名 + 与卡面一致性结论） */
    private CredentialMark credential;

    @Data
    public static class CredentialMark {

        /** 申请人报称的学号/工号 */
        @Size(max = 30, message = "学号/工号格式不正确")
        private String studentNo;

        /** 卡面/报称姓名 */
        @Size(max = 30, message = "姓名格式不正确")
        private String name;

        /** 报称信息与卡面是否一致 */
        private Boolean consistent;

        /** 核验补充说明（可选） */
        @Size(max = 100, message = "核验说明需 100 字以内")
        private String conclusion;
    }
}
