package com.lostfound.project.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 认领申请提交结果
 */
@Data
@Builder
public class ClaimSaveResult {

    private Long id;

    /** 认领单号（CL+日期+序号） */
    private String claimNo;

    /** 提交后状态（0 待验证） */
    private Integer status;

    private String statusLabel;

    private Boolean sensitive;

    /** 证件卡类认领提示（非证件卡类为 null） */
    private String sensitiveTip;
}
