package com.lostfound.project.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 招领处看板聚合结果（staff 视角，数据范围：招领处代管实物台账）
 */
@Data
@Builder
public class StaffDashboardVO {

    /** 时间范围键：month 本月 / quarter 近3月 / half 近半年 */
    private String range;

    /** 时间范围中文标签 */
    private String rangeLabel;

    /** 范围起止日期（含） */
    private LocalDate beginDate;

    private LocalDate endDate;

    /** 柱状图分组粒度：day 按日 / week 按7日 / month 按月 */
    private String bucketUnit;

    /** 分组粒度中文标签 */
    private String bucketLabel;

    /** 存量与期间规模指标 */
    private Metrics metrics;

    /** 期间出入库对比（柱状） */
    private Series flow;

    /** 期间入库类别分布（环形，大类归并，含"其他"兜底） */
    private List<CategorySlice> categories;

    /** 近 6 个月出入库趋势（折线） */
    private Series trend;

    /** 逾期预警列表（在库剩余保管天数 ≤ 7，按剩余天数升序） */
    private List<OverdueWarnItem> overdueWarn;

    @Data
    @Builder
    public static class Metrics {

        /** 在库件数（存量） */
        private Integer inStock;

        /** 已领出件数（存量） */
        private Integer outbound;

        /** 逾期上交件数（存量） */
        private Integer overdue;

        /** 预警件数（在库剩余 ≤ 预警线） */
        private Integer warnCount;

        /** 范围内入库件数 */
        private Integer rangeInbound;

        /** 范围内领出件数 */
        private Integer rangeOutbound;

        /** 配置的保管天数（sys_config[depot.overdue.days]） */
        private Integer overdueDays;

        /** 预警线天数（剩余保管天数 ≤ 7 视为预警） */
        private Integer warnDays;
    }

    /** 出入库双序列（labels 与两序列等长对齐，缺数补 0） */
    @Data
    @Builder
    public static class Series {

        private List<String> labels;

        private List<Long> inbound;

        private List<Long> outbound;
    }

    @Data
    @Builder
    public static class CategorySlice {

        /** 大类名称（无父级时为自身名称） */
        private String name;

        private Long value;
    }

    /** 逾期预警行（剩余天数实时计算，含可领出标记） */
    @Data
    @Builder
    public static class OverdueWarnItem {

        private Long id;

        private String depotNo;

        private String itemName;

        private String categoryName;

        private String coverImage;

        private String storageLocation;

        private LocalDateTime inboundTime;

        /** 保管截止时间（入库时间 + 保管天数） */
        private LocalDateTime deadline;

        /** 剩余保管天数（0 表示已到期待扫描） */
        private Long remainingDays;

        /** 存在验证通过的认领申请，可办理领出登记 */
        private Boolean outboundable;

        private String claimNo;

        private String claimantName;

        private Long foundItemId;
    }
}
