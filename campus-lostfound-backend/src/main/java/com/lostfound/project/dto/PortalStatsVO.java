package com.lostfound.project.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 门户首页统计聚合（用户端口径，与管理端看板同源实现）
 *
 * <p>口径说明：
 * <ul>
 *   <li>在架招领 = found.status ∈ {1,2}（大厅可见集合）；寻物中 = lost.status = 1；</li>
 *   <li>找回率 = 已归还 / 审核通过存续集合（status ∈ {1,2,3}，不限时间），
 *       与管理端看板找回率同一分母口径，仅去掉了时间窗；</li>
 *   <li>高找回率榜按大类归并（子类合计）；高发地点为在架招领的拾获地点聚合。</li>
 * </ul>
 */
@Data
@Builder
public class PortalStatsVO {

    /** 当前在架招领数（大厅可见） */
    private Long foundOpen;

    /** 寻物中启事数 */
    private Long lostSearching;

    /** 累计已归还招领数 */
    private Long returnedCount;

    /** 感谢评价累计条数（未隐藏） */
    private Long thanksCount;

    /** 平台整体找回率 %（0-100 保留 1 位小数；分母为 0 时 null） */
    private Double recoveryRate;

    /** 高找回率物品榜（按大类统计找回率，TOP5） */
    private List<RecoveryRank> recoveryRank;

    /** 失物高发地点榜（在架招领拾获地点聚合，TOP6） */
    private List<HotLocation> topLocations;

    @Data
    @Builder
    public static class RecoveryRank {

        /** 大类 ID（点击跳转大厅分类筛选） */
        private Long categoryId;

        /** 大类名 */
        private String name;

        /** 找回率 %（0-100 保留 1 位小数） */
        private Double rate;

        /** 已归还数 */
        private Long returned;

        /** 审核通过总数（分母） */
        private Long total;
    }

    @Data
    @Builder
    public static class HotLocation {

        /** 地点 ID（点击跳转大厅地点筛选） */
        private Long locationId;

        /** 地点名（建筑/区域短名） */
        private String name;

        /** 在架招领条数 */
        private Long value;
    }
}
