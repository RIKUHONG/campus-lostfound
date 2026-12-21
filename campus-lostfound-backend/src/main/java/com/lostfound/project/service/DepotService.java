package com.lostfound.project.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.lostfound.project.dto.DepotClaimQuery;
import com.lostfound.project.dto.DepotInboundRequest;
import com.lostfound.project.dto.DepotOutboundResult;
import com.lostfound.project.dto.DepotPageVO;
import com.lostfound.project.dto.DepotQuery;
import com.lostfound.project.dto.DepotSaveResult;
import com.lostfound.project.entity.DepotItem;

/**
 * 实物台账服务（staff 入库 / 三态台账 / 领出登记 / 逾期处理 / Excel 导出）
 */
public interface DepotService extends IService<DepotItem> {

    /**
     * 实物入库：生成台账（LF+日期+序号）并自动创建关联招领信息（source=staff，待审核），同一事务
     */
    DepotSaveResult inbound(DepotInboundRequest request, Long staffId);

    /**
     * 台账分页（在库含逾期倒计时 / 已领出 / 逾期上交三态，支持类别/关键词/时间筛选）
     */
    DepotPageVO page(DepotQuery query);

    /**
     * 领出登记：仅当关联招领存在验证通过的认领申请时可办理，记 outbound_time 并关联 claim_id
     *
     * @param claimId 认领申请ID（为空时自动取该招领下验证通过的申请）
     */
    DepotOutboundResult outbound(Long depotId, Long claimId, Long staffId);

    /**
     * 逾期扫描（定时任务与手动触发共用）：超期在库台账转逾期上交，
     * 关联招领关闭（原因"实物逾期上交，线下处理"），其待验证申请自动关闭并通知申请人
     *
     * @return 本轮转逾期的台账条数
     */
    int overdueScan();

    /**
     * 台账 Excel 导出（按当前筛选条件，SXSSF 流式生成 xlsx 字节）
     */
    byte[] exportLedger(DepotQuery query);

    /**
     * 认领记录 Excel 导出（staff 数据范围：招领处代管 + 证件卡类全部认领）
     */
    byte[] exportClaims(DepotClaimQuery query);
}
