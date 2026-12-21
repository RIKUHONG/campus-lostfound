package com.lostfound.project.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 管理端全局看板聚合结果（admin 视角，全平台数据，真实 GROUP BY 聚合）
 *
 * <p>发布口径统一为「审核通过」：招领 status ∈ {1,2,3}、寻物 status ∈ {1,2}，按 audit_time 落窗。
 */
@Data
@Builder
public class AdminDashboardVO {

    /** 时间范围键：30d / quarter / half */
    private String range;

    /** 时间范围中文标签 */
    private String rangeLabel;

    /** 范围起止日期（含） */
    private LocalDate beginDate;

    private LocalDate endDate;

    /** 趋势图分组粒度：day 按日 / week 按7日 / month 按月 */
    private String bucketUnit;

    /** 分组粒度中文标签 */
    private String bucketLabel;

    /** 生效筛选回显：分类（大类或子类 id 原样返回） */
    private Long categoryId;

    /** 分类全路径回显（如"电子设备-耳机"），未筛选为 null */
    private String categoryName;

    /** 生效筛选回显：地点（校区或建筑 id 原样返回） */
    private Long locationId;

    /** 地点全路径回显（如"主校区/图书馆"），未筛选为 null */
    private String locationName;

    /** 顶部次级指标条（数字密集呈现用，不占大卡片） */
    private Overview overview;

    /** ① 拾获/寻物发布趋势（双折线） */
    private Series publishTrend;

    /** ② 认领转化漏斗（发布→匹配→申请→验证通过→归还） */
    private List<FunnelStage> funnel;

    /** ③ 物品分类分布（环形，大类归并，含"其他"兜底） */
    private List<CategorySlice> categories;

    /** ④ 失物高发地点排行 TOP10（横向柱状，按招领拾获地点聚合） */
    private List<LocationBar> topLocations;

    /** ⑤ 找回率 + 平均找回时长（含近 7 日趋势迷你数据） */
    private Recovery recovery;

    /** ⑥ 在库实物与逾期预警（按大类堆叠 + 预警数） */
    private DepotStock depot;

    /** ⑦ 感谢墙热度 TOP（被感谢最多的人，横向条形） */
    private List<ThanksBar> thanksRank;

    /** ⑧ AI 识别调用统计（次数/成功率/平均耗时/趋势） */
    private AiStats ai;

    @Data
    @Builder
    public static class Overview {

        /** 窗口内审核通过招领数 */
        private Long foundPublished;

        /** 窗口内审核通过寻物数 */
        private Long lostPublished;

        /** 存量待审核数（招领 + 寻物，不限时间） */
        private Long pendingAudit;

        /** 窗口内新增认领申请数 */
        private Long claimCount;

        /** 窗口内完成归还数（双确认完成时间落窗） */
        private Long returnedCount;

        /** 窗口内感谢评价数 */
        private Long thanksTotal;

        /** 找回率 %（0-100 保留 1 位小数；分母为 0 时 null） */
        private Double recoveryRate;

        /** 平均找回时长（小时，保留 1 位小数；无样本时 null） */
        private Double avgRecoveryHours;

        /** 窗口内入库且当前在库件数 */
        private Long inStock;

        /** 窗口内入库且已逾期上交件数 */
        private Long overdue;

        /** 窗口内入库的逾期预警件数（剩余保管天数 ≤ 7） */
        private Long warnCount;

        /** 窗口内 AI 识别调用次数 */
        private Long aiCalls;

        /** AI 识别成功率 %（无调用时 null） */
        private Double aiSuccessRate;

        /** AI 识别平均耗时（毫秒，无样本时 null） */
        private Double aiAvgDurationMs;
    }

    /** 双序列趋势（labels 与两序列等长对齐，缺数补 0） */
    @Data
    @Builder
    public static class Series {

        private List<String> labels;

        /** 拾获招领（审核通过） */
        private List<Long> found;

        /** 寻物启事（审核通过） */
        private List<Long> lost;
    }

    /** 漏斗层（value 为真实计数，占比由前端按层计算） */
    @Data
    @Builder
    public static class FunnelStage {

        /** 层键：publish / match / apply / verify / return（下钻映射用） */
        private String key;

        private String name;

        private Long value;
    }

    @Data
    @Builder
    public static class CategorySlice {

        /** 大类 id（"其他"兜底片为 null），下钻内容审核页带该分类筛选 */
        private Long categoryId;

        private String name;

        private Long value;
    }

    @Data
    @Builder
    public static class LocationBar {

        /** 地点 id，下钻招领大厅带该地点筛选 */
        private Long locationId;

        private String name;

        private Long value;
    }

    @Data
    @Builder
    public static class Recovery {

        /** 窗口口径找回率 %（分母为 0 时 null） */
        private Double recoveryRate;

        /** 窗口口径平均找回时长（小时，无样本时 null） */
        private Double avgRecoveryHours;

        /** 窗口口径完成归还数（与漏斗"归还"层同源） */
        private Long returnedCount;

        /** 近 7 日标签（MM-dd） */
        private List<String> trendLabels;

        /** 近 7 日累计找回率 %（截至当日存量口径，平滑可比） */
        private List<Double> rateTrend;

        /** 近 7 日各日完成归还的平均找回时长（小时，当日无归还为 0） */
        private List<Double> durationTrend;
    }

    @Data
    @Builder
    public static class DepotStock {

        /** 窗口内入库且当前在库 */
        private Long inStock;

        /** 窗口内入库且已逾期上交 */
        private Long overdue;

        /** 窗口内入库的逾期预警（剩余 ≤ 7 天） */
        private Long warnCount;

        /** 按大类堆叠（在库 + 逾期上交，按剩余天数升序展示由前端处理） */
        private List<Stack> byCategory;
    }

    /** 台账大类堆叠（status=0 在库 / status=2 逾期上交） */
    @Data
    @Builder
    public static class Stack {

        private String name;

        private Long inStock;

        private Long overdue;
    }

    @Data
    @Builder
    public static class ThanksBar {

        private Long userId;

        /** 被感谢人昵称 */
        private String name;

        /** 收到感谢条数 */
        private Long value;

        /** 平均评分（1-5，保留 1 位小数） */
        private Double rating;
    }

    @Data
    @Builder
    public static class AiStats {

        /** 窗口内调用总次数 */
        private Long totalCount;

        /** 窗口内成功次数 */
        private Long successCount;

        /** 成功率 %（无调用时 null） */
        private Double successRate;

        /** 平均耗时（毫秒，无样本时 null） */
        private Double avgDurationMs;

        /** 业务来源拆分：拾获招领发布识别次数 */
        private Long foundCalls;

        /** 寻物启事发布识别次数 */
        private Long lostCalls;

        /** 台账入库识别次数 */
        private Long depotCalls;

        /** 与发布趋势同粒度的调用趋势标签 */
        private List<String> labels;

        /** 调用次数趋势 */
        private List<Long> callTrend;

        /** 成功次数趋势 */
        private List<Long> successTrend;
    }
}
