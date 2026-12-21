package com.lostfound.project.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 领出登记结果
 */
@Data
@Builder
public class DepotOutboundResult {

    private Long depotId;

    private String depotNo;

    private Long claimId;

    private String claimNo;

    private LocalDateTime outboundTime;

    private Integer status;

    private String statusLabel;
}
