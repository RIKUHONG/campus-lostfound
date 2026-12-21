package com.lostfound.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 认领申请提交请求（申请人从登录态获取，禁止前端传递）
 */
@Data
public class ClaimCreateRequest {

    @NotNull(message = "招领信息ID不能为空")
    private Long foundItemId;

    /** 关联寻物启事ID（从匹配报告发起时携带，可选，须为本人寻找中的寻物） */
    private Long lostItemId;

    /** 物品独有特征描述（防冒领核心，如"钥匙串上挂了一个蓝色小熊"） */
    @NotBlank(message = "请填写物品独有特征描述")
    @Size(min = 10, max = 500, message = "独有特征描述需 10-500 字，请具体描述仅失主知晓的细节")
    private String featureDesc;
}
