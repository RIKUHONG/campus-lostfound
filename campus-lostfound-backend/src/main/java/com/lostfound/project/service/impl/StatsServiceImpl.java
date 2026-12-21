package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.lostfound.project.common.ClaimStatus;
import com.lostfound.project.common.DepotStatus;
import com.lostfound.project.common.ItemStatus;
import com.lostfound.project.dto.AdminDashboardQuery;
import com.lostfound.project.dto.AdminDashboardVO;
import com.lostfound.project.dto.PortalStatsVO;
import com.lostfound.project.dto.StaffDashboardVO;
import com.lostfound.project.entity.AiRecognition;
import com.lostfound.project.entity.Category;
import com.lostfound.project.entity.Claim;
import com.lostfound.project.entity.DepotItem;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.Location;
import com.lostfound.project.entity.LostItem;
import com.lostfound.project.entity.MatchRecord;
import com.lostfound.project.entity.Thanks;
import com.lostfound.project.entity.User;
import com.lostfound.project.mapper.AiRecognitionMapper;
import com.lostfound.project.mapper.ClaimMapper;
import com.lostfound.project.mapper.DepotItemMapper;
import com.lostfound.project.mapper.FoundItemMapper;
import com.lostfound.project.mapper.LostItemMapper;
import com.lostfound.project.mapper.MatchRecordMapper;
import com.lostfound.project.mapper.ThanksMapper;
import com.lostfound.project.mapper.UserMapper;
import com.lostfound.project.service.CategoryService;
import com.lostfound.project.service.LocationService;
import com.lostfound.project.service.StatsService;
import com.lostfound.project.service.SysConfigService;
import com.lostfound.project.utils.ExcelUtils;
import com.lostfound.project.utils.JsonUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 数据统计服务实现（真实聚合，QueryWrapper.selectMaps + GROUP BY）
 *
 * <p>staff 看板数据范围：depot_item 全量（台账本身即招领处代管数据）
 * 与经 depot.found_item_id 关联的 claim；入库按 inbound_time、领出按 outbound_time 落窗。
 *
 * <p>admin 看板（TASK016）：全平台口径，发布 = 审核通过（audit_time 落窗），
 * 漏斗与找回指标口径见 {@link StatsService#adminDashboard}。
 */
@Service
@RequiredArgsConstructor
public class StatsServiceImpl implements StatsService {

    /** 预警线：在库剩余保管天数 ≤ 7 视为预警（与 DepotServiceImpl 口径一致） */
    private static final int WARN_DAYS = 7;
    private static final int WARN_LIMIT = 20;
    private static final int CATEGORY_TOP = 6;
    private static final int TREND_MONTHS = 6;

    private static final DateTimeFormatter DAY_KEY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("MM-dd");
    private static final DateTimeFormatter MONTH_KEY = DateTimeFormatter.ofPattern("yyyy-MM");

    /** 时间范围窗口：柱状图分组粒度随范围变化（日/7日/月） */
    private enum RangeWindow {
        MONTH("month", "本月", 0, "day", "按日"),
        QUARTER("quarter", "近3月", 2, "week", "按7日"),
        HALF("half", "近半年", 5, "month", "按月");

        final String key;
        final String label;
        final int backMonths;
        final String unit;
        final String unitLabel;

        RangeWindow(String key, String label, int backMonths, String unit, String unitLabel) {
            this.key = key;
            this.label = label;
            this.backMonths = backMonths;
            this.unit = unit;
            this.unitLabel = unitLabel;
        }

        static RangeWindow of(String key) {
            for (RangeWindow window : values()) {
                if (window.key.equalsIgnoreCase(key)) {
                    return window;
                }
            }
            return MONTH;
        }
    }

    private final DepotItemMapper depotItemMapper;
    private final ClaimMapper claimMapper;
    private final UserMapper userMapper;
    private final CategoryService categoryService;
    private final SysConfigService sysConfigService;
    private final LocationService locationService;
    private final FoundItemMapper foundItemMapper;
    private final LostItemMapper lostItemMapper;
    private final MatchRecordMapper matchRecordMapper;
    private final ThanksMapper thanksMapper;
    private final AiRecognitionMapper aiRecognitionMapper;

    @Override
    public StaffDashboardVO staffDashboard(String range) {
        RangeWindow window = RangeWindow.of(range);
        LocalDate today = LocalDate.now();
        LocalDate begin = today.withDayOfMonth(1).minusMonths(window.backMonths);
        int overdueDays = sysConfigService.getIntValue(SysConfigServiceImpl.KEY_DEPOT_OVERDUE_DAYS, 90);
        Map<Long, Category> categoryById = categoryService.list().stream()
                .collect(Collectors.toMap(Category::getId, c -> c, (a, b) -> a));

        return StaffDashboardVO.builder()
                .range(window.key)
                .rangeLabel(window.label)
                .beginDate(begin)
                .endDate(today)
                .bucketUnit(window.unit)
                .bucketLabel(window.unitLabel)
                .metrics(buildMetrics(begin, today, overdueDays))
                .flow(buildFlow(window, begin, today))
                .categories(buildCategories(begin, today, categoryById))
                .trend(buildTrend(today))
                .overdueWarn(buildOverdueWarn(overdueDays, categoryById))
                .build();
    }

    // ==================== 指标 ====================

    private StaffDashboardVO.Metrics buildMetrics(LocalDate begin, LocalDate end, int overdueDays) {
        Map<Integer, Long> stock = new HashMap<>();
        depotItemMapper.selectMaps(new QueryWrapper<DepotItem>()
                        .select("status", "COUNT(*) AS cnt")
                        .groupBy("status"))
                .forEach(row -> stock.put(intOf(row.get("status")), longOf(row.get("cnt"))));

        // 预警口径：剩余 ≤ WARN_DAYS 天 ⇔ inbound_time ≤ now + 预警线 - 保管天数
        LocalDateTime warnLine = LocalDateTime.now().plusDays(WARN_DAYS).minusDays(overdueDays);
        long warnCount = depotItemMapper.selectCount(new QueryWrapper<DepotItem>()
                .eq("status", DepotStatus.IN_STOCK)
                .le("inbound_time", warnLine));
        long rangeInbound = depotItemMapper.selectCount(new QueryWrapper<DepotItem>()
                .ge("inbound_time", begin.atStartOfDay())
                .le("inbound_time", end.atTime(LocalTime.MAX)));
        long rangeOutbound = depotItemMapper.selectCount(new QueryWrapper<DepotItem>()
                .isNotNull("outbound_time")
                .ge("outbound_time", begin.atStartOfDay())
                .le("outbound_time", end.atTime(LocalTime.MAX)));

        return StaffDashboardVO.Metrics.builder()
                .inStock(stockOf(stock, DepotStatus.IN_STOCK))
                .outbound(stockOf(stock, DepotStatus.OUTBOUND))
                .overdue(stockOf(stock, DepotStatus.OVERDUE))
                .warnCount((int) warnCount)
                .rangeInbound((int) rangeInbound)
                .rangeOutbound((int) rangeOutbound)
                .overdueDays(overdueDays)
                .warnDays(WARN_DAYS)
                .build();
    }

    private Integer stockOf(Map<Integer, Long> stock, int status) {
        return stock.getOrDefault(status, 0L).intValue();
    }

    // ==================== 出入库对比（柱状） ====================

    private StaffDashboardVO.Series buildFlow(RangeWindow window, LocalDate begin, LocalDate end) {
        Map<String, Long> inboundByDay = countByDay("inbound_time", begin, end);
        Map<String, Long> outboundByDay = countByDay("outbound_time", begin, end);
        List<String> labels = new ArrayList<>();
        List<Long> inbound = new ArrayList<>();
        List<Long> outbound = new ArrayList<>();

        switch (window.unit) {
            // 本月：逐日
            case "day" -> {
                for (LocalDate day = begin; !day.isAfter(end); day = day.plusDays(1)) {
                    labels.add(day.format(DAY_LABEL));
                    addBucket(inbound, outbound, inboundByDay, outboundByDay, day.format(DAY_KEY));
                }
            }
            // 近3月：7 日一组
            case "week" -> {
                for (LocalDate start = begin; !start.isAfter(end); ) {
                    LocalDate stop = start.plusDays(6);
                    long inSum = 0;
                    long outSum = 0;
                    for (LocalDate day = start; !day.isAfter(end) && !day.isAfter(stop); day = day.plusDays(1)) {
                        inSum += inboundByDay.getOrDefault(day.format(DAY_KEY), 0L);
                        outSum += outboundByDay.getOrDefault(day.format(DAY_KEY), 0L);
                    }
                    labels.add(start.format(DAY_LABEL));
                    inbound.add(inSum);
                    outbound.add(outSum);
                    start = stop.plusDays(1);
                }
            }
            // 近半年：逐月
            default -> {
                for (YearMonth month = YearMonth.from(begin), last = YearMonth.from(end);
                        !month.isAfter(last); month = month.plusMonths(1)) {
                    String prefix = month.format(MONTH_KEY);
                    labels.add(month.getMonthValue() + "月");
                    inbound.add(sumByPrefix(inboundByDay, prefix));
                    outbound.add(sumByPrefix(outboundByDay, prefix));
                }
            }
        }
        return StaffDashboardVO.Series.builder()
                .labels(labels).inbound(inbound).outbound(outbound)
                .build();
    }

    private void addBucket(List<Long> inbound, List<Long> outbound,
                           Map<String, Long> inboundByDay, Map<String, Long> outboundByDay, String key) {
        inbound.add(inboundByDay.getOrDefault(key, 0L));
        outbound.add(outboundByDay.getOrDefault(key, 0L));
    }

    private long sumByPrefix(Map<String, Long> byDay, String monthPrefix) {
        return byDay.entrySet().stream()
                .filter(e -> e.getKey().startsWith(monthPrefix))
                .mapToLong(Map.Entry::getValue).sum();
    }

    // ==================== 近 6 个月趋势（折线） ====================

    private StaffDashboardVO.Series buildTrend(LocalDate today) {
        LocalDate begin = today.withDayOfMonth(1).minusMonths(TREND_MONTHS - 1L);
        Map<String, Long> inboundByDay = countByDay("inbound_time", begin, today);
        Map<String, Long> outboundByDay = countByDay("outbound_time", begin, today);

        List<String> labels = new ArrayList<>();
        List<Long> inbound = new ArrayList<>();
        List<Long> outbound = new ArrayList<>();
        for (YearMonth month = YearMonth.from(begin), last = YearMonth.from(today);
                !month.isAfter(last); month = month.plusMonths(1)) {
            String prefix = month.format(MONTH_KEY);
            labels.add(month.getMonthValue() + "月");
            inbound.add(sumByPrefix(inboundByDay, prefix));
            outbound.add(sumByPrefix(outboundByDay, prefix));
        }
        return StaffDashboardVO.Series.builder()
                .labels(labels).inbound(inbound).outbound(outbound)
                .build();
    }

    // ==================== 类别分布（环形，大类归并） ====================

    private List<StaffDashboardVO.CategorySlice> buildCategories(LocalDate begin, LocalDate end,
                                                                 Map<Long, Category> categoryById) {
        Map<Long, Long> byCategory = new HashMap<>();
        depotItemMapper.selectMaps(new QueryWrapper<DepotItem>()
                        .select("category_id", "COUNT(*) AS cnt")
                        .ge("inbound_time", begin.atStartOfDay())
                        .le("inbound_time", end.atTime(LocalTime.MAX))
                        .groupBy("category_id"))
                .forEach(row -> byCategory.put(longOf(row.get("category_id")), longOf(row.get("cnt"))));
        if (byCategory.isEmpty()) {
            return List.of();
        }

        Map<String, Long> byTop = new LinkedHashMap<>();
        byCategory.forEach((categoryId, count) ->
                byTop.merge(topCategoryName(categoryId, categoryById), count, Long::sum));
        List<Map.Entry<String, Long>> sorted = byTop.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .toList();

        List<StaffDashboardVO.CategorySlice> slices = new ArrayList<>();
        sorted.stream().limit(CATEGORY_TOP).forEach(e -> slices.add(
                StaffDashboardVO.CategorySlice.builder().name(e.getKey()).value(e.getValue()).build()));
        if (sorted.size() > CATEGORY_TOP) {
            long rest = sorted.stream().skip(CATEGORY_TOP).mapToLong(Map.Entry::getValue).sum();
            slices.add(StaffDashboardVO.CategorySlice.builder().name("其他").value(rest).build());
        }
        return slices;
    }

    /** 子类归并到大类名（顶级返回自身名称，未知分类返回"未分类"） */
    private String topCategoryName(Long categoryId, Map<Long, Category> byId) {
        Category category = categoryId == null ? null : byId.get(categoryId);
        if (category == null) {
            return "未分类";
        }
        if (category.getParentId() != null && category.getParentId() != 0) {
            Category parent = byId.get(category.getParentId());
            return parent == null ? category.getName() : parent.getName();
        }
        return category.getName();
    }

    // ==================== 逾期预警列表 ====================

    private List<StaffDashboardVO.OverdueWarnItem> buildOverdueWarn(int overdueDays,
                                                                    Map<Long, Category> categoryById) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime warnLine = now.plusDays(WARN_DAYS).minusDays(overdueDays);
        List<DepotItem> warns = depotItemMapper.selectList(new QueryWrapper<DepotItem>()
                .eq("status", DepotStatus.IN_STOCK)
                .le("inbound_time", warnLine)
                .orderByAsc("inbound_time")
                .last("LIMIT " + WARN_LIMIT));
        if (warns.isEmpty()) {
            return List.of();
        }

        Set<Long> foundIds = warns.stream().map(DepotItem::getFoundItemId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Claim> verifiedByFound = foundIds.isEmpty() ? Map.of()
                : claimMapper.selectList(new QueryWrapper<Claim>()
                                .in("found_item_id", foundIds)
                                .in("status", ClaimStatus.VERIFIED, ClaimStatus.RETURNED))
                        .stream().collect(Collectors.toMap(Claim::getFoundItemId, c -> c, (a, b) -> a));
        Set<Long> userIds = verifiedByFound.values().stream()
                .map(Claim::getApplicantUserId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, User> users = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                        .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));

        return warns.stream().map(depot -> {
            LocalDateTime deadline = depot.getInboundTime() == null ? null
                    : depot.getInboundTime().plusDays(overdueDays);
            long remaining = deadline == null ? 0
                    : Math.max(0, (Duration.between(now, deadline).toHours() + 23) / 24);
            Claim claim = verifiedByFound.get(depot.getFoundItemId());
            User applicant = claim == null ? null : users.get(claim.getApplicantUserId());
            List<String> images = JsonUtils.parseStringList(depot.getImages());
            return StaffDashboardVO.OverdueWarnItem.builder()
                    .id(depot.getId())
                    .depotNo(depot.getDepotNo())
                    .itemName(depot.getItemName())
                    .categoryName(topCategoryName(depot.getCategoryId(), categoryById))
                    .coverImage(images.isEmpty() ? null : images.get(0))
                    .storageLocation(depot.getStorageLocation())
                    .inboundTime(depot.getInboundTime())
                    .deadline(deadline)
                    .remainingDays(remaining)
                    .outboundable(claim != null)
                    .claimNo(claim == null ? null : claim.getClaimNo())
                    .claimantName(applicant == null ? null : applicant.getNickname())
                    .foundItemId(depot.getFoundItemId())
                    .build();
        }).collect(Collectors.toList());
    }

    // ==================== 聚合工具 ====================

    /** 按日 GROUP BY（DATE_FORMAT），后续在 Java 侧折叠为日/7日/月桶 */
    private Map<String, Long> countByDay(String column, LocalDate begin, LocalDate end) {
        Map<String, Long> byDay = new HashMap<>();
        depotItemMapper.selectMaps(new QueryWrapper<DepotItem>()
                        .select("DATE_FORMAT(" + column + ", '%Y-%m-%d') AS dim", "COUNT(*) AS cnt")
                        .isNotNull(column)
                        .ge(column, begin.atStartOfDay())
                        .le(column, end.atTime(LocalTime.MAX))
                        .groupBy("DATE_FORMAT(" + column + ", '%Y-%m-%d')"))
                .forEach(row -> byDay.put(String.valueOf(row.get("dim")), longOf(row.get("cnt"))));
        return byDay;
    }

    private int intOf(Object value) {
        return value == null ? 0 : Integer.parseInt(String.valueOf(value));
    }

    private long longOf(Object value) {
        return value == null ? 0L : Long.parseLong(String.valueOf(value));
    }

    private double doubleOf(Object value) {
        return value == null ? 0.0 : Double.parseDouble(String.valueOf(value));
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    // ==================== 管理端全局看板（TASK016，全平台口径） ====================

    private static final int ADMIN_CATEGORY_TOP = 6;
    private static final int LOCATION_TOP = 10;
    private static final int THANKS_TOP = 8;
    private static final int RATE_TREND_DAYS = 7;
    private static final int REPORT_MAX_MONTHS = 12;
    private static final DateTimeFormatter SQL_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 管理端时间范围：趋势分组粒度随范围变化（日/7日/月） */
    private enum AdminRange {
        D30("30d", "近30天", "day", "按日"),
        QUARTER("quarter", "近3月", "week", "按7日"),
        HALF("half", "近半年", "month", "按月");

        final String key;
        final String label;
        final String unit;
        final String unitLabel;

        AdminRange(String key, String label, String unit, String unitLabel) {
            this.key = key;
            this.label = label;
            this.unit = unit;
            this.unitLabel = unitLabel;
        }

        static AdminRange of(String key) {
            for (AdminRange range : values()) {
                if (range.key.equalsIgnoreCase(key)) {
                    return range;
                }
            }
            return D30;
        }
    }

    /** 生效筛选：分类/地点 id 集合（null 表示不过滤）+ 两套字典 */
    private record AdminFilter(Set<Long> categoryIds, Set<Long> locationIds,
                               Map<Long, Category> categoryById, Map<Long, Location> locationById) {

        boolean scoped() {
            return categoryIds != null || locationIds != null;
        }
    }

    /** 趋势桶（start/stop 含两端） */
    private record Bucket(String label, LocalDate start, LocalDate stop) {
    }

    @Override
    public AdminDashboardVO adminDashboard(AdminDashboardQuery query) {
        AdminRange range = AdminRange.of(query.getRange());
        LocalDate today = LocalDate.now();
        LocalDate begin = switch (range) {
            case QUARTER -> today.withDayOfMonth(1).minusMonths(2);
            case HALF -> today.withDayOfMonth(1).minusMonths(5);
            default -> today.minusDays(29);
        };
        AdminFilter filter = loadAdminFilter(query);
        int overdueDays = sysConfigService.getIntValue(SysConfigServiceImpl.KEY_DEPOT_OVERDUE_DAYS, 90);

        // 发布口径分状态聚合：找回率分母（审核通过）与分子（已归还）一次取得
        Map<Integer, Long> foundByStatus = new HashMap<>();
        foundItemMapper.selectMaps(foundCohortWrapper(filter, begin, today)
                        .select("status", "COUNT(*) AS cnt").groupBy("status"))
                .forEach(row -> foundByStatus.put(intOf(row.get("status")), longOf(row.get("cnt"))));
        long foundPublished = foundByStatus.values().stream().mapToLong(Long::longValue).sum();
        long foundReturned = foundByStatus.getOrDefault(ItemStatus.FOUND_RETURNED, 0L);

        Map<String, Long> foundByDay = countFoundByDay(filter, begin, today);
        Map<String, Long> lostByDay = countLostByDay(filter, begin, today);
        long lostPublished = lostByDay.values().stream().mapToLong(Long::longValue).sum();

        String cohortSql = foundCohortSql(filter, begin, today);
        long matched = matchedCount(cohortSql);
        long applied = claimCount(cohortSql);
        long verified = claimCount(cohortSql, ClaimStatus.VERIFIED, ClaimStatus.RETURNED);
        long funnelReturned = confirmedCount(cohortSql);
        Double avgRecoveryHours = cohortAvgRecoveryHours(cohortSql);

        AdminDashboardVO.AiStats aiStats = buildAiStats(range, filter, begin, today);
        AdminDashboardVO.DepotStock depotStock = buildDepotStock(filter, begin, today, overdueDays);
        long thanksTotal = thanksMapper.selectCount(thanksWindowWrapper(filter, begin, today));

        return AdminDashboardVO.builder()
                .range(range.key)
                .rangeLabel(range.label)
                .beginDate(begin)
                .endDate(today)
                .bucketUnit(range.unit)
                .bucketLabel(range.unitLabel)
                .categoryId(query.getCategoryId())
                .categoryName(categoryPath(query.getCategoryId(), filter.categoryById()))
                .locationId(query.getLocationId())
                .locationName(locationPath(query.getLocationId(), filter.locationById()))
                .overview(AdminDashboardVO.Overview.builder()
                        .foundPublished(foundPublished)
                        .lostPublished(lostPublished)
                        .pendingAudit(pendingAuditCount(filter))
                        .claimCount(windowClaimCount(filter, begin, today))
                        .returnedCount(windowReturnedCount(filter, begin, today))
                        .thanksTotal(thanksTotal)
                        .recoveryRate(foundPublished == 0 ? null
                                : round1(foundReturned * 100.0 / foundPublished))
                        .avgRecoveryHours(avgRecoveryHours)
                        .inStock(depotStock.getInStock())
                        .overdue(depotStock.getOverdue())
                        .warnCount(depotStock.getWarnCount())
                        .aiCalls(aiStats.getTotalCount())
                        .aiSuccessRate(aiStats.getSuccessRate())
                        .aiAvgDurationMs(aiStats.getAvgDurationMs())
                        .build())
                .publishTrend(buildPublishTrend(range, begin, today, foundByDay, lostByDay))
                .funnel(buildFunnel(foundPublished, matched, applied, verified, funnelReturned))
                .categories(buildAdminCategories(filter, begin, today))
                .topLocations(buildTopLocations(filter, begin, today))
                .recovery(buildRecovery(foundPublished, foundReturned, funnelReturned, avgRecoveryHours, filter))
                .depot(depotStock)
                .thanksRank(buildThanksRank(filter, begin, today))
                .ai(aiStats)
                .build();
    }

    // ---------- 发布口径（审核通过）通用条件 ----------

    /** F 锚定集合：窗口内审核通过的招领（status ∈ {1,2,3}），含分类/地点过滤 */
    private QueryWrapper<FoundItem> foundCohortWrapper(AdminFilter filter, LocalDate begin, LocalDate end) {
        return new QueryWrapper<FoundItem>()
                .in(filter.categoryIds() != null, "category_id", filter.categoryIds())
                .in(filter.locationIds() != null, "location_id", filter.locationIds())
                .isNotNull("audit_time")
                .ge("audit_time", begin.atStartOfDay())
                .le("audit_time", end.atTime(LocalTime.MAX))
                .in("status", ItemStatus.FOUND_OPEN, ItemStatus.FOUND_CLAIMING, ItemStatus.FOUND_RETURNED);
    }

    private QueryWrapper<LostItem> lostCohortWrapper(AdminFilter filter, LocalDate begin, LocalDate end) {
        return new QueryWrapper<LostItem>()
                .in(filter.categoryIds() != null, "category_id", filter.categoryIds())
                .in(filter.locationIds() != null, "location_id", filter.locationIds())
                .isNotNull("audit_time")
                .ge("audit_time", begin.atStartOfDay())
                .le("audit_time", end.atTime(LocalTime.MAX))
                .in("status", ItemStatus.LOST_SEARCHING, ItemStatus.LOST_FOUND);
    }

    private Map<String, Long> countFoundByDay(AdminFilter filter, LocalDate begin, LocalDate end) {
        Map<String, Long> byDay = new HashMap<>();
        foundItemMapper.selectMaps(foundCohortWrapper(filter, begin, end)
                        .select("DATE_FORMAT(audit_time, '%Y-%m-%d') AS dim", "COUNT(*) AS cnt")
                        .groupBy("DATE_FORMAT(audit_time, '%Y-%m-%d')"))
                .forEach(row -> byDay.put(String.valueOf(row.get("dim")), longOf(row.get("cnt"))));
        return byDay;
    }

    private Map<String, Long> countLostByDay(AdminFilter filter, LocalDate begin, LocalDate end) {
        Map<String, Long> byDay = new HashMap<>();
        lostItemMapper.selectMaps(lostCohortWrapper(filter, begin, end)
                        .select("DATE_FORMAT(audit_time, '%Y-%m-%d') AS dim", "COUNT(*) AS cnt")
                        .groupBy("DATE_FORMAT(audit_time, '%Y-%m-%d')"))
                .forEach(row -> byDay.put(String.valueOf(row.get("dim")), longOf(row.get("cnt"))));
        return byDay;
    }

    /** F 锚定集合 SQL（inSql 用；子查询不走逻辑删除插件，须显式 deleted = 0） */
    private String foundCohortSql(AdminFilter filter, LocalDate begin, LocalDate end) {
        StringBuilder sql = new StringBuilder("SELECT id FROM found_item WHERE deleted = 0")
                .append(" AND audit_time IS NOT NULL")
                .append(" AND status IN (").append(ItemStatus.FOUND_OPEN).append(',')
                .append(ItemStatus.FOUND_CLAIMING).append(',').append(ItemStatus.FOUND_RETURNED).append(')')
                .append(" AND audit_time >= '").append(begin.atStartOfDay().format(SQL_TIME)).append('\'')
                .append(" AND audit_time <= '").append(end.atTime(LocalTime.MAX).format(SQL_TIME)).append('\'');
        appendIdFilter(sql, "category_id", filter.categoryIds());
        appendIdFilter(sql, "location_id", filter.locationIds());
        return sql.toString();
    }

    /** 全平台范围 SQL（不限时间与状态，供认领/感谢/台账地点联动过滤） */
    private String foundScopeSql(AdminFilter filter) {
        StringBuilder sql = new StringBuilder("SELECT id FROM found_item WHERE deleted = 0");
        appendIdFilter(sql, "category_id", filter.categoryIds());
        appendIdFilter(sql, "location_id", filter.locationIds());
        return sql.toString();
    }

    private void appendIdFilter(StringBuilder sql, String column, Set<Long> ids) {
        if (ids != null && !ids.isEmpty()) {
            sql.append(" AND ").append(column).append(" IN (")
                    .append(ids.stream().map(String::valueOf).collect(Collectors.joining(","))).append(')');
        }
    }

    // ---------- 漏斗各层 ----------

    /** 匹配层：F 中存在 match_record 的信息数（按信息去重） */
    private long matchedCount(String cohortSql) {
        return matchRecordMapper.selectMaps(new QueryWrapper<MatchRecord>()
                        .select("COUNT(DISTINCT found_item_id) AS cnt")
                        .inSql("found_item_id", cohortSql))
                .stream().findFirst().map(row -> longOf(row.get("cnt"))).orElse(0L);
    }

    /** 申请/验证通过层：F 下的 claim 计数（statuses 为空查全部） */
    private long claimCount(String cohortSql, Integer... statuses) {
        return claimMapper.selectCount(new QueryWrapper<Claim>()
                .inSql("found_item_id", cohortSql)
                .in(statuses != null && statuses.length > 0, "status", List.of(statuses)));
    }

    /** 归还层：F 下双确认完成的申请数 */
    private long confirmedCount(String cohortSql) {
        return claimMapper.selectCount(new QueryWrapper<Claim>()
                .inSql("found_item_id", cohortSql)
                .isNotNull("handover_time")
                .isNotNull("receive_time"));
    }

    private long windowClaimCount(AdminFilter filter, LocalDate begin, LocalDate end) {
        return claimMapper.selectCount(new QueryWrapper<Claim>()
                .ge("create_time", begin.atStartOfDay())
                .le("create_time", end.atTime(LocalTime.MAX))
                .inSql(filter.scoped(), "found_item_id", foundScopeSql(filter)));
    }

    private long windowReturnedCount(AdminFilter filter, LocalDate begin, LocalDate end) {
        return claimMapper.selectCount(new QueryWrapper<Claim>()
                .isNotNull("handover_time")
                .isNotNull("receive_time")
                .ge("receive_time", begin.atStartOfDay())
                .le("receive_time", end.atTime(LocalTime.MAX))
                .inSql(filter.scoped(), "found_item_id", foundScopeSql(filter)));
    }

    private long pendingAuditCount(AdminFilter filter) {
        long foundPending = foundItemMapper.selectCount(new QueryWrapper<FoundItem>()
                .eq("status", ItemStatus.FOUND_AUDITING)
                .in(filter.categoryIds() != null, "category_id", filter.categoryIds())
                .in(filter.locationIds() != null, "location_id", filter.locationIds()));
        long lostPending = lostItemMapper.selectCount(new QueryWrapper<LostItem>()
                .eq("status", ItemStatus.LOST_AUDITING)
                .in(filter.categoryIds() != null, "category_id", filter.categoryIds())
                .in(filter.locationIds() != null, "location_id", filter.locationIds()));
        return foundPending + lostPending;
    }

    // ---------- ① 发布趋势 / ② 漏斗 ----------

    private List<Bucket> buildBuckets(AdminRange range, LocalDate begin, LocalDate end) {
        List<Bucket> buckets = new ArrayList<>();
        switch (range.unit) {
            // 近30天：逐日
            case "day" -> {
                for (LocalDate day = begin; !day.isAfter(end); day = day.plusDays(1)) {
                    buckets.add(new Bucket(day.format(DAY_LABEL), day, day));
                }
            }
            // 近3月：7 日一组
            case "week" -> {
                for (LocalDate start = begin; !start.isAfter(end); ) {
                    LocalDate stop = start.plusDays(6);
                    if (stop.isAfter(end)) {
                        stop = end;
                    }
                    buckets.add(new Bucket(start.format(DAY_LABEL), start, stop));
                    start = stop.plusDays(1);
                }
            }
            // 近半年：逐月
            default -> {
                for (YearMonth month = YearMonth.from(begin), last = YearMonth.from(end);
                        !month.isAfter(last); month = month.plusMonths(1)) {
                    LocalDate start = month.atDay(1).isBefore(begin) ? begin : month.atDay(1);
                    LocalDate stop = month.atEndOfMonth().isAfter(end) ? end : month.atEndOfMonth();
                    buckets.add(new Bucket(month.getMonthValue() + "月", start, stop));
                }
            }
        }
        return buckets;
    }

    private long sumBucket(Map<String, Long> byDay, Bucket bucket) {
        long sum = 0;
        for (LocalDate day = bucket.start(); !day.isAfter(bucket.stop()); day = day.plusDays(1)) {
            sum += byDay.getOrDefault(day.format(DAY_KEY), 0L);
        }
        return sum;
    }

    private AdminDashboardVO.Series buildPublishTrend(AdminRange range, LocalDate begin, LocalDate end,
                                                      Map<String, Long> foundByDay, Map<String, Long> lostByDay) {
        List<String> labels = new ArrayList<>();
        List<Long> found = new ArrayList<>();
        List<Long> lost = new ArrayList<>();
        for (Bucket bucket : buildBuckets(range, begin, end)) {
            labels.add(bucket.label());
            found.add(sumBucket(foundByDay, bucket));
            lost.add(sumBucket(lostByDay, bucket));
        }
        return AdminDashboardVO.Series.builder().labels(labels).found(found).lost(lost).build();
    }

    private List<AdminDashboardVO.FunnelStage> buildFunnel(long published, long matched,
                                                           long applied, long verified, long returned) {
        return List.of(
                AdminDashboardVO.FunnelStage.builder().key("publish").name("发布").value(published).build(),
                AdminDashboardVO.FunnelStage.builder().key("match").name("匹配").value(matched).build(),
                AdminDashboardVO.FunnelStage.builder().key("apply").name("申请").value(applied).build(),
                AdminDashboardVO.FunnelStage.builder().key("verify").name("验证通过").value(verified).build(),
                AdminDashboardVO.FunnelStage.builder().key("return").name("归还").value(returned).build());
    }

    // ---------- ③ 分类分布 / ④ 高发地点 ----------

    /** 招领 + 寻物（审核通过）合计，子类归并大类，TOP6 + 其他兜底 */
    private List<AdminDashboardVO.CategorySlice> buildAdminCategories(AdminFilter filter,
                                                                      LocalDate begin, LocalDate end) {
        Map<Long, Long> byCategory = new HashMap<>();
        foundItemMapper.selectMaps(foundCohortWrapper(filter, begin, end)
                        .select("category_id", "COUNT(*) AS cnt").groupBy("category_id"))
                .forEach(row -> mergeCount(byCategory, row.get("category_id"), row.get("cnt")));
        lostItemMapper.selectMaps(lostCohortWrapper(filter, begin, end)
                        .select("category_id", "COUNT(*) AS cnt").groupBy("category_id"))
                .forEach(row -> mergeCount(byCategory, row.get("category_id"), row.get("cnt")));
        if (byCategory.isEmpty()) {
            return List.of();
        }

        Map<Long, Long> byTop = new LinkedHashMap<>();
        byCategory.forEach((categoryId, count) -> byTop.merge(topCategoryId(categoryId, filter), count, Long::sum));
        List<Map.Entry<Long, Long>> sorted = byTop.entrySet().stream()
                .sorted(Map.Entry.<Long, Long>comparingByValue().reversed()).toList();

        List<AdminDashboardVO.CategorySlice> slices = new ArrayList<>();
        sorted.stream().limit(ADMIN_CATEGORY_TOP).forEach(e -> slices.add(
                AdminDashboardVO.CategorySlice.builder()
                        .categoryId(e.getKey() == 0L ? null : e.getKey())
                        .name(topCategoryLabel(e.getKey(), filter))
                        .value(e.getValue()).build()));
        if (sorted.size() > ADMIN_CATEGORY_TOP) {
            long rest = sorted.stream().skip(ADMIN_CATEGORY_TOP).mapToLong(Map.Entry::getValue).sum();
            slices.add(AdminDashboardVO.CategorySlice.builder().name("其他").value(rest).build());
        }
        return slices;
    }

    /** 大类 id（顶级返回自身；未知分类返回 0 以归并进"未分类"） */
    private Long topCategoryId(Long categoryId, AdminFilter filter) {
        Category category = categoryId == null ? null : filter.categoryById().get(categoryId);
        if (category == null) {
            return 0L;
        }
        if (category.getParentId() != null && category.getParentId() != 0
                && filter.categoryById().containsKey(category.getParentId())) {
            return category.getParentId();
        }
        return category.getId();
    }

    private String topCategoryLabel(Long topId, AdminFilter filter) {
        Category category = filter.categoryById().get(topId);
        return category == null ? "未分类" : category.getName();
    }

    private void mergeCount(Map<Long, Long> target, Object key, Object cnt) {
        if (key != null) {
            target.merge(longOf(key), longOf(cnt), Long::sum);
        }
    }

    /** 失物高发地点：窗口内审核通过招领按拾获地点聚合（失物实际出现的位置） */
    private List<AdminDashboardVO.LocationBar> buildTopLocations(AdminFilter filter,
                                                                 LocalDate begin, LocalDate end) {
        return foundItemMapper.selectMaps(foundCohortWrapper(filter, begin, end)
                        .select("location_id", "COUNT(*) AS cnt")
                        .isNotNull("location_id")
                        .groupBy("location_id")
                        .orderByDesc("cnt")
                        .last("LIMIT " + LOCATION_TOP))
                .stream().map(row -> {
                    Long locationId = longOf(row.get("location_id"));
                    Location location = filter.locationById().get(locationId);
                    return AdminDashboardVO.LocationBar.builder()
                            .locationId(locationId)
                            .name(location == null ? "未知地点" : location.getName())
                            .value(longOf(row.get("cnt")))
                            .build();
                }).collect(Collectors.toList());
    }

    // ---------- ⑤ 找回率 + 平均找回时长 ----------

    private AdminDashboardVO.Recovery buildRecovery(long foundPublished, long foundReturned,
                                                    long funnelReturned, Double avgHours, AdminFilter filter) {
        // 近 7 日累计口径找回率：按上架日全量分组（status=3 计入分子），前缀累计后取近 7 日快照
        Map<String, long[]> auditedByDay = new HashMap<>();
        foundItemMapper.selectMaps(new QueryWrapper<FoundItem>()
                        .select("DATE_FORMAT(audit_time, '%Y-%m-%d') AS dim", "COUNT(*) AS total",
                                "SUM(CASE WHEN status = 3 THEN 1 ELSE 0 END) AS returned")
                        .in(filter.categoryIds() != null, "category_id", filter.categoryIds())
                        .in(filter.locationIds() != null, "location_id", filter.locationIds())
                        .isNotNull("audit_time")
                        .in("status", ItemStatus.FOUND_OPEN, ItemStatus.FOUND_CLAIMING, ItemStatus.FOUND_RETURNED)
                        .groupBy("DATE_FORMAT(audit_time, '%Y-%m-%d')"))
                .forEach(row -> auditedByDay.put(String.valueOf(row.get("dim")),
                        new long[]{longOf(row.get("total")), longOf(row.get("returned"))}));

        LocalDate today = LocalDate.now();
        Map<String, Double> rateSnapshot = new HashMap<>();
        if (!auditedByDay.isEmpty()) {
            LocalDate firstDay = LocalDate.parse(auditedByDay.keySet().stream()
                    .min(String::compareTo).orElse(today.format(DAY_KEY)));
            long total = 0;
            long returned = 0;
            double lastRate = 0.0;
            for (LocalDate day = firstDay; !day.isAfter(today); day = day.plusDays(1)) {
                long[] value = auditedByDay.get(day.format(DAY_KEY));
                if (value != null) {
                    total += value[0];
                    returned += value[1];
                }
                if (total > 0) {
                    lastRate = round1(returned * 100.0 / total);
                }
                rateSnapshot.put(day.format(DAY_KEY), lastRate);
            }
        }

        Map<String, Double> durationByDay = recoveryDurationByDay(filter);
        List<String> labels = new ArrayList<>();
        List<Double> rates = new ArrayList<>();
        List<Double> durations = new ArrayList<>();
        for (int i = RATE_TREND_DAYS - 1; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            labels.add(day.format(DAY_LABEL));
            rates.add(rateSnapshot.getOrDefault(day.format(DAY_KEY), 0.0));
            durations.add(durationByDay.getOrDefault(day.format(DAY_KEY), 0.0));
        }
        return AdminDashboardVO.Recovery.builder()
                .recoveryRate(foundPublished == 0 ? null : round1(foundReturned * 100.0 / foundPublished))
                .avgRecoveryHours(avgHours)
                .returnedCount(funnelReturned)
                .trendLabels(labels)
                .rateTrend(rates)
                .durationTrend(durations)
                .build();
    }

    /** 近 7 日各日完成归还的平均找回时长（receive_time - 拾获时间，小时） */
    private Map<String, Double> recoveryDurationByDay(AdminFilter filter) {
        LocalDate begin = LocalDate.now().minusDays(RATE_TREND_DAYS - 1L);
        List<Claim> claims = claimMapper.selectList(new QueryWrapper<Claim>()
                .select("found_item_id", "receive_time")
                .isNotNull("handover_time")
                .isNotNull("receive_time")
                .ge("receive_time", begin.atStartOfDay())
                .le("receive_time", LocalDateTime.now())
                .inSql(filter.scoped(), "found_item_id", foundScopeSql(filter)));
        if (claims.isEmpty()) {
            return Map.of();
        }
        Map<Long, LocalDateTime> pickupById = loadPickupTimes(claims.stream()
                .map(Claim::getFoundItemId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<String, List<Double>> hoursByDay = new HashMap<>();
        for (Claim claim : claims) {
            LocalDateTime pickup = pickupById.get(claim.getFoundItemId());
            if (pickup == null || claim.getReceiveTime() == null) {
                continue;
            }
            double hours = Math.max(0, Duration.between(pickup, claim.getReceiveTime()).toMinutes() / 60.0);
            hoursByDay.computeIfAbsent(claim.getReceiveTime().toLocalDate().format(DAY_KEY), k -> new ArrayList<>())
                    .add(hours);
        }
        return hoursByDay.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                e -> round1(e.getValue().stream().mapToDouble(d -> d).average().orElse(0))));
    }

    /** 窗口口径（F 锚定）平均找回时长 = avg(receive_time - 拾获时间)，无样本返回 null */
    private Double cohortAvgRecoveryHours(String cohortSql) {
        List<Claim> claims = claimMapper.selectList(new QueryWrapper<Claim>()
                .select("found_item_id", "receive_time")
                .isNotNull("handover_time")
                .isNotNull("receive_time")
                .inSql("found_item_id", cohortSql));
        if (claims.isEmpty()) {
            return null;
        }
        Map<Long, LocalDateTime> pickupById = loadPickupTimes(claims.stream()
                .map(Claim::getFoundItemId).filter(Objects::nonNull).collect(Collectors.toSet()));
        return claims.stream()
                .filter(claim -> pickupById.containsKey(claim.getFoundItemId()) && claim.getReceiveTime() != null)
                .mapToDouble(claim -> Math.max(0,
                        Duration.between(pickupById.get(claim.getFoundItemId()), claim.getReceiveTime())
                                .toMinutes() / 60.0))
                .average().stream().mapToObj(this::round1).findFirst().orElse(null);
    }

    private Map<Long, LocalDateTime> loadPickupTimes(Set<Long> foundIds) {
        if (foundIds.isEmpty()) {
            return Map.of();
        }
        return foundItemMapper.selectList(new QueryWrapper<FoundItem>()
                        .select("id", "pickup_time")
                        .in("id", foundIds)).stream()
                .filter(found -> found.getPickupTime() != null)
                .collect(Collectors.toMap(FoundItem::getId, FoundItem::getPickupTime, (a, b) -> a));
    }

    // ---------- ⑥ 在库实物与逾期预警 ----------

    private QueryWrapper<DepotItem> depotWindowWrapper(AdminFilter filter, LocalDate begin, LocalDate end) {
        // inSql 的 SQL 参数在条件为 false 时也会被求值，locationIds 为 null（未选地点筛选）时必须先判空，
        // 否则 .stream() 触发 NPE（修复：不筛选地点时传空串，条件不成立不会拼进 SQL）
        String depotLocationSql = filter.locationIds() == null ? "" : "SELECT id FROM found_item WHERE deleted = 0 AND location_id IN ("
                + filter.locationIds().stream().map(String::valueOf)
                        .collect(Collectors.joining(",")) + ")";
        return new QueryWrapper<DepotItem>()
                .ge("inbound_time", begin.atStartOfDay())
                .le("inbound_time", end.atTime(LocalTime.MAX))
                .in(filter.categoryIds() != null, "category_id", filter.categoryIds())
                .inSql(filter.locationIds() != null, "found_item_id", depotLocationSql);
    }

    /** 窗口内入库的台账存量：在库/逾期预警计数 + 按大类堆叠（仅 0 在库与 2 逾期上计入图） */
    private AdminDashboardVO.DepotStock buildDepotStock(AdminFilter filter, LocalDate begin,
                                                        LocalDate end, int overdueDays) {
        Map<Integer, Long> byStatus = new HashMap<>();
        depotItemMapper.selectMaps(depotWindowWrapper(filter, begin, end)
                        .select("status", "COUNT(*) AS cnt").groupBy("status"))
                .forEach(row -> byStatus.put(intOf(row.get("status")), longOf(row.get("cnt"))));

        Map<Long, long[]> byTop = new LinkedHashMap<>();
        depotItemMapper.selectMaps(depotWindowWrapper(filter, begin, end)
                        .select("category_id", "status", "COUNT(*) AS cnt")
                        .groupBy("category_id", "status"))
                .forEach(row -> {
                    Long topId = topCategoryId(row.get("category_id") == null ? null
                            : longOf(row.get("category_id")), filter);
                    int status = intOf(row.get("status"));
                    if (status == DepotStatus.IN_STOCK || status == DepotStatus.OVERDUE) {
                        long[] pair = byTop.computeIfAbsent(topId, k -> new long[2]);
                        pair[status == DepotStatus.IN_STOCK ? 0 : 1] += longOf(row.get("cnt"));
                    }
                });

        List<Map.Entry<Long, long[]>> sorted = byTop.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue()[0] + b.getValue()[1],
                        a.getValue()[0] + a.getValue()[1])).toList();
        List<AdminDashboardVO.Stack> stacks = new ArrayList<>();
        sorted.stream().limit(ADMIN_CATEGORY_TOP).forEach(e -> stacks.add(
                AdminDashboardVO.Stack.builder()
                        .name(topCategoryLabel(e.getKey(), filter))
                        .inStock(e.getValue()[0])
                        .overdue(e.getValue()[1]).build()));
        if (sorted.size() > ADMIN_CATEGORY_TOP) {
            long inSum = 0;
            long overdueSum = 0;
            for (Map.Entry<Long, long[]> entry : sorted) {
                inSum += entry.getValue()[0];
                overdueSum += entry.getValue()[1];
            }
            stacks.add(AdminDashboardVO.Stack.builder().name("其他")
                    .inStock(inSum).overdue(overdueSum).build());
        }

        LocalDateTime warnLine = LocalDateTime.now().plusDays(WARN_DAYS).minusDays(overdueDays);
        Long warnCount = depotItemMapper.selectCount(depotWindowWrapper(filter, begin, end)
                .eq("status", DepotStatus.IN_STOCK)
                .le("inbound_time", warnLine));
        return AdminDashboardVO.DepotStock.builder()
                .inStock(byStatus.getOrDefault(DepotStatus.IN_STOCK, 0L))
                .overdue(byStatus.getOrDefault(DepotStatus.OVERDUE, 0L))
                .warnCount(warnCount)
                .byCategory(stacks)
                .build();
    }

    // ---------- ⑦ 感谢墙热度 ----------

    private QueryWrapper<Thanks> thanksWindowWrapper(AdminFilter filter, LocalDate begin, LocalDate end) {
        return new QueryWrapper<Thanks>()
                .ge("create_time", begin.atStartOfDay())
                .le("create_time", end.atTime(LocalTime.MAX))
                .inSql(filter.scoped(), "claim_id",
                        "SELECT id FROM claim WHERE deleted = 0 AND found_item_id IN ("
                                + foundScopeSql(filter) + ")");
    }

    /** 被感谢最多的用户 TOP（分类/地点经 claim→found 链路联动） */
    private List<AdminDashboardVO.ThanksBar> buildThanksRank(AdminFilter filter, LocalDate begin, LocalDate end) {
        List<Map<String, Object>> rows = thanksMapper.selectMaps(thanksWindowWrapper(filter, begin, end)
                .select("to_user_id", "COUNT(*) AS cnt", "AVG(rating) AS avg_rating")
                .isNotNull("to_user_id")
                .groupBy("to_user_id")
                .orderByDesc("cnt")
                .last("LIMIT " + THANKS_TOP));
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Long, User> users = userMapper.selectBatchIds(rows.stream()
                        .map(row -> longOf(row.get("to_user_id"))).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));
        return rows.stream().map(row -> {
            Long userId = longOf(row.get("to_user_id"));
            User user = users.get(userId);
            return AdminDashboardVO.ThanksBar.builder()
                    .userId(userId)
                    .name(user == null ? "已注销用户" : user.getNickname())
                    .value(longOf(row.get("cnt")))
                    .rating(row.get("avg_rating") == null ? null : round1(doubleOf(row.get("avg_rating"))))
                    .build();
        }).collect(Collectors.toList());
    }

    // ---------- ⑧ AI 识别调用统计 ----------

    private QueryWrapper<AiRecognition> recognitionWindow(AdminFilter filter, LocalDate begin, LocalDate end) {
        QueryWrapper<AiRecognition> wrapper = new QueryWrapper<AiRecognition>()
                .ge("create_time", begin.atStartOfDay())
                .le("create_time", end.atTime(LocalTime.MAX));
        if (filter.scoped()) {
            // Recognition happens before publishing. Attribute scoped calls only after the same
            // user's image has been attached to a matching found/lost/depot publication.
            StringBuilder found = new StringBuilder("SELECT 1 FROM found_item f WHERE f.deleted=0"
                    + " AND f.user_id=ai_recognition.user_id"
                    + " AND JSON_CONTAINS(COALESCE(f.images,'[]'),JSON_QUOTE(ai_recognition.image_url))");
            StringBuilder lost = new StringBuilder("SELECT 1 FROM lost_item l WHERE l.deleted=0"
                    + " AND l.user_id=ai_recognition.user_id"
                    + " AND JSON_CONTAINS(COALESCE(l.images,'[]'),JSON_QUOTE(ai_recognition.image_url))");
            appendIdFilter(found, "f.category_id", filter.categoryIds());
            appendIdFilter(found, "f.location_id", filter.locationIds());
            appendIdFilter(lost, "l.category_id", filter.categoryIds());
            appendIdFilter(lost, "l.location_id", filter.locationIds());
            wrapper.apply("((biz_type IN ('found','depot') AND EXISTS (" + found
                    + ")) OR (biz_type='lost' AND EXISTS (" + lost + ")))" );
        }
        return wrapper;
    }

    private AdminDashboardVO.AiStats buildAiStats(AdminRange range, AdminFilter filter, LocalDate begin, LocalDate end) {
        Map<String, Object> totals = aiRecognitionMapper.selectMaps(recognitionWindow(filter, begin, end)
                        .select("COUNT(*) AS total",
                                "SUM(CASE WHEN status = 'success' THEN 1 ELSE 0 END) AS ok",
                                "AVG(duration_ms) AS avg_ms"))
                .stream().findFirst().orElse(Map.of());
        long total = longOf(totals.get("total"));
        long ok = longOf(totals.get("ok"));

        Map<String, Long> byBiz = new HashMap<>();
        aiRecognitionMapper.selectMaps(recognitionWindow(filter, begin, end)
                        .select("biz_type", "COUNT(*) AS cnt")
                        .groupBy("biz_type"))
                .forEach(row -> byBiz.put(String.valueOf(row.get("biz_type")), longOf(row.get("cnt"))));

        Map<String, Long> callsByDay = new HashMap<>();
        Map<String, Long> okByDay = new HashMap<>();
        aiRecognitionMapper.selectMaps(recognitionWindow(filter, begin, end)
                        .select("DATE_FORMAT(create_time, '%Y-%m-%d') AS dim", "COUNT(*) AS cnt",
                                "SUM(CASE WHEN status = 'success' THEN 1 ELSE 0 END) AS ok")
                        .groupBy("DATE_FORMAT(create_time, '%Y-%m-%d')"))
                .forEach(row -> {
                    callsByDay.put(String.valueOf(row.get("dim")), longOf(row.get("cnt")));
                    okByDay.put(String.valueOf(row.get("dim")), longOf(row.get("ok")));
                });

        List<String> labels = new ArrayList<>();
        List<Long> callTrend = new ArrayList<>();
        List<Long> successTrend = new ArrayList<>();
        for (Bucket bucket : buildBuckets(range, begin, end)) {
            labels.add(bucket.label());
            callTrend.add(sumBucket(callsByDay, bucket));
            successTrend.add(sumBucket(okByDay, bucket));
        }
        return AdminDashboardVO.AiStats.builder()
                .totalCount(total)
                .successCount(ok)
                .successRate(total == 0 ? null : round1(ok * 100.0 / total))
                .avgDurationMs(totals.get("avg_ms") == null ? null : round1(doubleOf(totals.get("avg_ms"))))
                .foundCalls(byBiz.getOrDefault("found", 0L))
                .lostCalls(byBiz.getOrDefault("lost", 0L))
                .depotCalls(byBiz.getOrDefault("depot", 0L))
                .labels(labels)
                .callTrend(callTrend)
                .successTrend(successTrend)
                .build();
    }

    // ---------- 门户首页（TASK017，用户端口径） ----------

    private static final int PORTAL_RANK_TOP = 5;
    private static final int PORTAL_LOCATION_TOP = 6;

    @Override
    public PortalStatsVO portalStats() {
        long foundOpen = foundItemMapper.selectCount(new QueryWrapper<FoundItem>()
                .in("status", ItemStatus.FOUND_OPEN, ItemStatus.FOUND_CLAIMING));
        long lostSearching = lostItemMapper.selectCount(new QueryWrapper<LostItem>()
                .eq("status", ItemStatus.LOST_SEARCHING));
        long returned = foundItemMapper.selectCount(new QueryWrapper<FoundItem>()
                .eq("status", ItemStatus.FOUND_RETURNED));
        long audited = foundItemMapper.selectCount(new QueryWrapper<FoundItem>()
                .in("status", ItemStatus.FOUND_OPEN, ItemStatus.FOUND_CLAIMING, ItemStatus.FOUND_RETURNED));
        long thanksCount = thanksMapper.selectCount(new QueryWrapper<Thanks>().eq("hidden", 0));

        AdminFilter filter = loadAdminFilter(new AdminDashboardQuery());
        return PortalStatsVO.builder()
                .foundOpen(foundOpen)
                .lostSearching(lostSearching)
                .returnedCount(returned)
                .thanksCount(thanksCount)
                .recoveryRate(audited == 0 ? null : round1(returned * 100.0 / audited))
                .recoveryRank(buildRecoveryRank(filter))
                .topLocations(buildHotLocations(filter))
                .build();
    }

    /** 高找回率榜：审核通过存续集合按大类归并（total 分母 / status=3 分子），找回率降序 TOP5 */
    private List<PortalStatsVO.RecoveryRank> buildRecoveryRank(AdminFilter filter) {
        Map<Long, long[]> byTop = new HashMap<>();
        foundItemMapper.selectMaps(new QueryWrapper<FoundItem>()
                        .select("category_id", "COUNT(*) AS total",
                                "SUM(CASE WHEN status = 3 THEN 1 ELSE 0 END) AS returned")
                        .in("status", ItemStatus.FOUND_OPEN, ItemStatus.FOUND_CLAIMING, ItemStatus.FOUND_RETURNED)
                        .groupBy("category_id"))
                .forEach(row -> {
                    if (row.get("category_id") == null) {
                        return;
                    }
                    Long topId = topCategoryId(longOf(row.get("category_id")), filter);
                    if (topId == 0L) {
                        return;
                    }
                    long[] pair = byTop.computeIfAbsent(topId, k -> new long[2]);
                    pair[0] += longOf(row.get("total"));
                    pair[1] += longOf(row.get("returned"));
                });
        return byTop.entrySet().stream()
                .sorted((a, b) -> {
                    double rateGap = rateOf(b.getValue()) - rateOf(a.getValue());
                    if (rateGap != 0) {
                        return rateGap > 0 ? 1 : -1;
                    }
                    int totalGap = Long.compare(b.getValue()[0], a.getValue()[0]);
                    return totalGap != 0 ? totalGap : Long.compare(a.getKey(), b.getKey());
                })
                .limit(PORTAL_RANK_TOP)
                .map(entry -> PortalStatsVO.RecoveryRank.builder()
                        .categoryId(entry.getKey())
                        .name(topCategoryLabel(entry.getKey(), filter))
                        .rate(round1(rateOf(entry.getValue())))
                        .returned(entry.getValue()[1])
                        .total(entry.getValue()[0])
                        .build())
                .collect(Collectors.toList());
    }

    private double rateOf(long[] pair) {
        return pair[0] == 0 ? 0 : pair[1] * 100.0 / pair[0];
    }

    /** 失物高发地点：在架招领（大厅可见集合）按拾获地点聚合 TOP6 */
    private List<PortalStatsVO.HotLocation> buildHotLocations(AdminFilter filter) {
        return foundItemMapper.selectMaps(new QueryWrapper<FoundItem>()
                        .select("location_id", "COUNT(*) AS cnt")
                        .in("status", ItemStatus.FOUND_OPEN, ItemStatus.FOUND_CLAIMING)
                        .isNotNull("location_id")
                        .groupBy("location_id")
                        .orderByDesc("cnt")
                        .last("LIMIT " + PORTAL_LOCATION_TOP))
                .stream()
                .map(row -> {
                    Long locationId = longOf(row.get("location_id"));
                    Location location = filter.locationById().get(locationId);
                    return PortalStatsVO.HotLocation.builder()
                            .locationId(locationId)
                            .name(location == null ? "未知地点" : location.getName())
                            .value(longOf(row.get("cnt")))
                            .build();
                })
                .collect(Collectors.toList());
    }

    // ---------- 月度报表（POI 导出） ----------

    @Override
    public byte[] monthlyReport(int months) {
        int span = Math.max(1, Math.min(REPORT_MAX_MONTHS, months));
        LocalDate today = LocalDate.now();
        YearMonth first = YearMonth.from(today).minusMonths(span - 1L);
        LocalDateTime firstStart = first.atDay(1).atStartOfDay();

        // 拾获：按审核通过月分组（当月上架 cohort，status=3 为已归还样本）
        Map<String, long[]> foundByMonth = new HashMap<>();
        foundItemMapper.selectMaps(new QueryWrapper<FoundItem>()
                        .select("DATE_FORMAT(audit_time, '%Y-%m') AS dim", "COUNT(*) AS total",
                                "SUM(CASE WHEN status = 3 THEN 1 ELSE 0 END) AS returned")
                        .isNotNull("audit_time")
                        .in("status", ItemStatus.FOUND_OPEN, ItemStatus.FOUND_CLAIMING, ItemStatus.FOUND_RETURNED)
                        .ge("audit_time", firstStart)
                        .groupBy("DATE_FORMAT(audit_time, '%Y-%m')"))
                .forEach(row -> foundByMonth.put(String.valueOf(row.get("dim")),
                        new long[]{longOf(row.get("total")), longOf(row.get("returned"))}));

        Map<String, Long> lostByMonth = countByMonth(lostItemMapper.selectMaps(new QueryWrapper<LostItem>()
                .select("DATE_FORMAT(audit_time, '%Y-%m') AS dim", "COUNT(*) AS cnt")
                .isNotNull("audit_time")
                .in("status", ItemStatus.LOST_SEARCHING, ItemStatus.LOST_FOUND)
                .ge("audit_time", firstStart)
                .groupBy("DATE_FORMAT(audit_time, '%Y-%m')")));
        Map<String, Long> claimByMonth = countByMonth(claimMapper.selectMaps(new QueryWrapper<Claim>()
                .select("DATE_FORMAT(create_time, '%Y-%m') AS dim", "COUNT(*) AS cnt")
                .ge("create_time", firstStart)
                .groupBy("DATE_FORMAT(create_time, '%Y-%m')")));
        Map<String, Long> returnedByMonth = countByMonth(claimMapper.selectMaps(new QueryWrapper<Claim>()
                .select("DATE_FORMAT(receive_time, '%Y-%m') AS dim", "COUNT(*) AS cnt")
                .isNotNull("handover_time")
                .isNotNull("receive_time")
                .ge("receive_time", firstStart)
                .groupBy("DATE_FORMAT(receive_time, '%Y-%m')")));

        List<List<String>> rows = new ArrayList<>();
        long sumFound = 0;
        long sumFoundReturned = 0;
        long sumLost = 0;
        long sumClaim = 0;
        long sumReturn = 0;
        for (YearMonth month = first; !month.isAfter(YearMonth.from(today)); month = month.plusMonths(1)) {
            String key = month.format(MONTH_KEY);
            long[] found = foundByMonth.getOrDefault(key, new long[2]);
            long lost = lostByMonth.getOrDefault(key, 0L);
            long claim = claimByMonth.getOrDefault(key, 0L);
            long returned = returnedByMonth.getOrDefault(key, 0L);
            sumFound += found[0];
            sumFoundReturned += found[1];
            sumLost += lost;
            sumClaim += claim;
            sumReturn += returned;
            rows.add(monthRow(month, found[0], lost, claim, returned, found[1]));
        }
        rows.add(List.of("合计", String.valueOf(sumFound), String.valueOf(sumLost),
                String.valueOf(sumClaim), String.valueOf(sumReturn),
                sumFound == 0 ? "—" : round1(sumFoundReturned * 100.0 / sumFound) + "%"));
        return ExcelUtils.build("月度运营报表",
                List.of("月份", "拾获发布量", "寻物发布量", "认领申请量", "归还完成量", "找回率"), rows);
    }

    private List<String> monthRow(YearMonth month, long found, long lost,
                                  long claim, long returned, long foundReturned) {
        return List.of(month.getYear() + "年" + month.getMonthValue() + "月",
                String.valueOf(found), String.valueOf(lost), String.valueOf(claim),
                String.valueOf(returned), found == 0 ? "—" : round1(foundReturned * 100.0 / found) + "%");
    }

    private Map<String, Long> countByMonth(List<Map<String, Object>> rows) {
        Map<String, Long> byMonth = new HashMap<>();
        rows.forEach(row -> byMonth.put(String.valueOf(row.get("dim")), longOf(row.get("cnt"))));
        return byMonth;
    }

    // ---------- 筛选与字典 ----------

    private AdminFilter loadAdminFilter(AdminDashboardQuery query) {
        Map<Long, Category> categoryById = categoryService.list().stream()
                .collect(Collectors.toMap(Category::getId, c -> c, (a, b) -> a));
        Map<Long, Location> locationById = locationService.list().stream()
                .collect(Collectors.toMap(Location::getId, l -> l, (a, b) -> a));
        Map<Long, List<Long>> categoryChildren = childrenIndex(categoryById.values(),
                Category::getId, Category::getParentId);
        Map<Long, List<Long>> locationChildren = childrenIndex(locationById.values(),
                Location::getId, Location::getParentId);
        Set<Long> categoryIds = query.getCategoryId() == null ? null
                : expandIds(query.getCategoryId(), categoryChildren);
        Set<Long> locationIds = query.getLocationId() == null ? null
                : expandIds(query.getLocationId(), locationChildren);
        return new AdminFilter(categoryIds, locationIds, categoryById, locationById);
    }

    /** 分类/地点两级树 → parent → children 索引（大类/校区归并子级用） */
    private <T> Map<Long, List<Long>> childrenIndex(Collection<T> nodes,
                                                    Function<T, Long> idGetter,
                                                    Function<T, Long> parentGetter) {
        Map<Long, List<Long>> children = new HashMap<>();
        nodes.forEach(node -> {
            Long parentId = parentGetter.apply(node);
            if (parentId != null && parentId != 0) {
                children.computeIfAbsent(parentId, k -> new ArrayList<>()).add(idGetter.apply(node));
            }
        });
        return children;
    }

    private Set<Long> expandIds(Long id, Map<Long, List<Long>> children) {
        Set<Long> ids = new HashSet<>();
        ids.add(id);
        ids.addAll(children.getOrDefault(id, List.of()));
        return ids;
    }

    private String categoryPath(Long id, Map<Long, Category> byId) {
        Category category = id == null ? null : byId.get(id);
        if (category == null) {
            return null;
        }
        if (category.getParentId() != null && category.getParentId() != 0) {
            Category parent = byId.get(category.getParentId());
            return parent == null ? category.getName() : parent.getName() + "-" + category.getName();
        }
        return category.getName();
    }

    private String locationPath(Long id, Map<Long, Location> byId) {
        Location location = id == null ? null : byId.get(id);
        if (location == null) {
            return null;
        }
        if (location.getParentId() != null && location.getParentId() != 0) {
            Location parent = byId.get(location.getParentId());
            return parent == null ? location.getName() : parent.getName() + "/" + location.getName();
        }
        return location.getName();
    }
}
