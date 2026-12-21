package com.lostfound.project.dto;

import lombok.Data;

/**
 * 认领列表查询（我发起的 / 我收到的 / staff 审核队列共用）
 */
@Data
public class ClaimQuery {

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    /** 状态筛选（null 查全部：0 待验证 / 1 验证通过 / 2 已拒绝 / 3 已归还 / 4 已关闭） */
    private Integer status;

    /** staff 队列专用：仅看证件卡类（category.sensitive=1）认领 */
    private Boolean sensitiveOnly;

    /** 管理端仲裁列表专用：仅看争议相关（争议中 + 已仲裁）认领 */
    private Boolean disputeOnly;

    /** 管理端仲裁列表专用：争议标记精确过滤（1 争议中 / 2 已仲裁） */
    private Integer dispute;
}
