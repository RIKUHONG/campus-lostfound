package com.lostfound.project.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 台账行视图（三态 tab 共用；在库行携带逾期倒计时与可领出标记）
 */
@Data
@Builder
public class DepotItemVO {

    private Long id;

    private String depotNo;

    private String itemName;

    private Long categoryId;

    private String categoryName;

    private String coverImage;

    private Integer imageCount;

    private String storageLocation;

    private String remark;

    private LocalDateTime inboundTime;

    private LocalDateTime outboundTime;

    /** 0 在库 / 1 已领出 / 2 逾期上交 */
    private Integer status;

    private String statusLabel;

    /** 领出关联的认领申请ID */
    private Long claimId;

    /** 已领出=领出关联单号；在库=当前验证通过待领出的单号 */
    private String claimNo;

    private String claimantName;

    private Long foundItemId;

    /** 关联招领状态（0 待审核 / 1 招领中 / 2 待认领 / 3 已归还 / 4 已关闭） */
    private Integer foundStatus;

    private String foundStatusLabel;

    /** 保管截止时间（入库时间 + sys_config[depot.overdue.days]） */
    private LocalDateTime overdueDeadline;

    /** 在库=剩余保管天数（0 表示已到期待扫描）；逾期=已超期天数；已领出=null */
    private Long overdueDays;

    /** 在库且存在验证通过的认领申请，可办理领出登记 */
    private Boolean outboundable;
}
