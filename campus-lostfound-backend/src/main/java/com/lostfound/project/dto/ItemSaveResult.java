package com.lostfound.project.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 发布/编辑提交结果（招领/寻物共用）
 */
@Data
@Builder
public class ItemSaveResult {

    private Long id;

    /** 提交后状态（发布与重新提交均为 0 待审核） */
    private Integer status;

    private String statusLabel;

    private Boolean sensitive;

    /** 证件卡类发布提示（非证件卡类为 null） */
    private String sensitiveTip;
}
