package com.lostfound.project.service;

import com.lostfound.project.dto.AdminDashboardQuery;
import com.lostfound.project.dto.AdminDashboardVO;
import com.lostfound.project.dto.PortalStatsVO;
import com.lostfound.project.dto.StaffDashboardVO;

/**
 * 数据统计服务（看板 / 榜单统一口径，TASK015/016/017 共用同一实现）
 *
 * <p>口径说明：
 * <ul>
 *   <li>staff 看板：仅统计招领处代管数据（depot_item 全量 + 经 depot.found_item_id
 *       关联的 claim），不越权统计用户自发布信息；</li>
 *   <li>入库 = depot_item.inbound_time 落入统计窗口；领出 = outbound_time 落入窗口；</li>
 *   <li>预警 = 在库且剩余保管天数 ≤ 7（含已到期），剩余天数按小时向上取整为天；</li>
 *   <li>管理端看板（TASK016）与用户端首页榜单（TASK017）在本服务上扩展各自视角方法，
 *       三视角数据同源同口径。</li>
 * </ul>
 */
public interface StatsService {

    /**
     * 招领处看板聚合（指标 / 出入库对比 / 类别分布 / 近6月趋势 / 逾期预警一次返回）
     *
     * @param range month 本月 / quarter 近3月 / half 近半年（非法值回退本月）
     */
    StaffDashboardVO staffDashboard(String range);

    /**
     * 管理端全局看板聚合（全平台口径，时间范围/分类/地点筛选可组合联动全部图表）
     *
     * <p>核心口径（漏斗，锚定集合 F = 窗口内审核通过的招领，audit_time 落窗且 status ∈ {1,2,3}，
     * 含分类/地点过滤）：
     * <ul>
     *   <li>发布 = |F|（审核通过数）；</li>
     *   <li>匹配 = F 中存在 match_record 的信息数（按信息去重）；</li>
     *   <li>申请 = F 下的 claim 总数（不去重，同人同物仅一条待验证，多条历史申请均计入）；</li>
     *   <li>验证通过 = F 下 claim.status ∈ {1 验证通过, 3 已归还} 的申请数；</li>
     *   <li>归还 = F 下 handover_time 与 receive_time 均非空的申请数（双确认数）。</li>
     * </ul>
     *
     * <p>找回率 = 已归还 found / 审核通过 found（同为 F 集合，status=3 占比）；
     * 平均找回时长 = avg(receive_time - found.pickup_time)，单位小时；
     * 分类分布 = 招领 + 寻物（审核通过）按大类归并合计；失物高发地点 = 招领拾获地点聚合；
     * 在库/逾期预警 = 窗口内入库的台账存量（分类直接过滤，地点经关联招领过滤）；
     * 感谢热度 = thanks.create_time 落窗（分类/地点经 claim→found 链路过滤）；
     * AI 识别 = ai_recognition.create_time 落窗（识别记录无分类/地点维度，仅时间联动）。
     */
    AdminDashboardVO adminDashboard(AdminDashboardQuery query);

    /**
     * 门户首页统计聚合（TASK017，用户端口径）
     *
     * <p>在架招领 = status ∈ {1,2}；寻物中 = status = 1；找回率与管理端同一分母口径
     * （审核通过存续集合 status ∈ {1,2,3}，不限时间）；高找回率榜按大类归并 TOP5、
     * 高发地点为在架招领拾获地点聚合 TOP6，与看板数据同源同口径。
     */
    PortalStatsVO portalStats();

    /**
     * 月度运营报表 xlsx（近 months 个月逐月汇总 + 合计行）
     *
     * <p>列：月份 / 拾获发布量 / 寻物发布量 / 认领申请量 / 归还完成量 / 找回率。
     * 发布按 audit_time 落月（审核通过口径），认领按 create_time 落月，
     * 归还按双确认完成时间（receive_time）落月，找回率 = 当月上架招领中已归还占比。
     *
     * @param months 统计月数（1-12，缺省 6）
     */
    byte[] monthlyReport(int months);
}
