package com.lostfound.project.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 归还双确认单侧确认结果（handover / receive 共用）
 */
@Data
@Builder
public class ReturnConfirmResult {

    private Long claimId;

    /** 确认后申请状态（仍为 1 验证通过，或双确认完成置 3 已归还） */
    private Integer status;

    private String statusLabel;

    private LocalDateTime handoverTime;

    private LocalDateTime receiveTime;

    /** 本次确认是否完成双确认（两时间均非空并已触发全部联动） */
    private Boolean returned;
}
