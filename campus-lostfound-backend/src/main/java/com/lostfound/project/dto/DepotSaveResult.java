package com.lostfound.project.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 实物入库结果（台账与招领信息同事务生成）
 */
@Data
@Builder
public class DepotSaveResult {

    private Long depotId;

    private String depotNo;

    private Long foundItemId;

    /** 台账状态（入库即在库） */
    private Integer status;

    private String statusLabel;

    /** 关联招领状态（入库即待审核，走内容审核流） */
    private Integer foundStatus;

    private String foundStatusLabel;
}
