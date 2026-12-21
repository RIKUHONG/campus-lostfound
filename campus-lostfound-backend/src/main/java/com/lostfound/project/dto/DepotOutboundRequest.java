package com.lostfound.project.dto;

import lombok.Data;

/**
 * 领出登记请求（claimId 可空：为空时自动取该台账关联招领下验证通过的认领申请）
 */
@Data
public class DepotOutboundRequest {

    private Long claimId;
}
