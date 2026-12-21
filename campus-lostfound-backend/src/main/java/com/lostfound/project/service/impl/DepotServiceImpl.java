package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.lostfound.project.common.ClaimStatus;
import com.lostfound.project.common.DepotStatus;
import com.lostfound.project.common.ItemStatus;
import com.lostfound.project.common.NotifyType;
import com.lostfound.project.dto.DepotClaimQuery;
import com.lostfound.project.dto.DepotInboundRequest;
import com.lostfound.project.dto.DepotItemVO;
import com.lostfound.project.dto.DepotOutboundResult;
import com.lostfound.project.dto.DepotPageVO;
import com.lostfound.project.dto.DepotQuery;
import com.lostfound.project.dto.DepotSaveResult;
import com.lostfound.project.dto.VisionResult;
import com.lostfound.project.entity.Category;
import com.lostfound.project.entity.Claim;
import com.lostfound.project.entity.DepotItem;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.Location;
import com.lostfound.project.entity.User;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.mapper.ClaimMapper;
import com.lostfound.project.mapper.DepotItemMapper;
import com.lostfound.project.mapper.FoundItemMapper;
import com.lostfound.project.mapper.UserMapper;
import com.lostfound.project.service.CategoryService;
import com.lostfound.project.service.DepotService;
import com.lostfound.project.service.LocationService;
import com.lostfound.project.service.NotificationService;
import com.lostfound.project.service.SysConfigService;
import com.lostfound.project.utils.ExcelUtils;
import com.lostfound.project.utils.JsonUtils;
import com.lostfound.project.utils.SensitiveUtils;
import com.lostfound.project.utils.SensitiveWords;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 实物台账服务实现
 * 入库与招领信息同事务生成；领出以台账行乐观更新防并发；逾期扫描读 sys_config[depot.overdue.days]
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DepotServiceImpl extends ServiceImpl<DepotItemMapper, DepotItem> implements DepotService {

    private static final String SOURCE_STAFF = "staff";
    private static final String BIZ_TYPE_CLAIM = "claim";
    private static final String VERIFY_TYPE_FEATURE = "feature";
    private static final String VERIFY_TYPE_CREDENTIAL = "credential";
    private static final String CLOSE_REASON_OVERDUE = "实物逾期上交，线下处理";
    private static final DateTimeFormatter DEPOT_NO_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter EXCEL_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int MAX_IMAGES = 9;
    private static final int IMAGE_URL_MAX = 500;
    /** 逾期预警阈值：在库剩余保管天数 ≤ 7 视为预警（含已到期） */
    private static final int WARN_DAYS = 7;
    private static final int EXPORT_LIMIT = 50000;
    private static final int SCAN_BATCH_LIMIT = 1000;
    private static final int SUMMARY_LIMIT = 60;

    private final FoundItemMapper foundItemMapper;
    private final ClaimMapper claimMapper;
    private final UserMapper userMapper;
    private final CategoryService categoryService;
    private final LocationService locationService;
    private final SysConfigService sysConfigService;
    private final NotificationService notificationService;

    // ==================== 入库 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DepotSaveResult inbound(DepotInboundRequest request, Long staffId) {
        requireLogin(staffId);
        String itemName = request.getItemName().trim();
        String title = StringUtils.hasText(request.getTitle()) ? request.getTitle().trim() : itemName;
        String hitWord = SensitiveWords.findFirst(title, request.getDescription());
        if (hitWord != null) {
            throw new CustomException("内容包含违禁词「" + hitWord + "」，请修改后提交");
        }
        checkCategory(request.getCategoryId());
        checkLocation(request.getLocationId());
        if (request.getPickupTime().isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new CustomException("拾获时间不能晚于当前时间");
        }
        List<String> images = cleanImages(request.getImages());
        String imageJson = JsonUtils.toJson(images);
        String aiFeatures = request.getAiFeatures() == null ? null : JsonUtils.toJson(request.getAiFeatures());
        String locationDetail = StringUtils.hasText(request.getLocationDetail())
                ? request.getLocationDetail().trim() : null;

        FoundItem found = new FoundItem();
        found.setTitle(title);
        found.setCategoryId(request.getCategoryId());
        found.setUserId(staffId);
        found.setSource(SOURCE_STAFF);
        found.setImages(imageJson);
        found.setAiFeatures(aiFeatures);
        found.setDescription(request.getDescription().trim());
        found.setPickupTime(request.getPickupTime());
        found.setLocationId(request.getLocationId());
        found.setLocationDetail(locationDetail);
        found.setStatus(ItemStatus.FOUND_AUDITING);
        found.setViewCount(0);
        found.setDeleted(0);
        foundItemMapper.insert(found);

        DepotItem depot = new DepotItem();
        depot.setFoundItemId(found.getId());
        depot.setCategoryId(request.getCategoryId());
        depot.setItemName(itemName);
        depot.setImages(imageJson);
        depot.setStorageLocation(request.getStorageLocation().trim());
        depot.setKeeperUserId(staffId);
        depot.setInboundTime(LocalDateTime.now());
        depot.setStatus(DepotStatus.IN_STOCK);
        depot.setRemark(StringUtils.hasText(request.getRemark()) ? request.getRemark().trim() : null);
        depot.setDeleted(0);
        insertWithDepotNo(depot);

        foundItemMapper.update(null, Wrappers.<FoundItem>lambdaUpdate()
                .eq(FoundItem::getId, found.getId())
                .set(FoundItem::getDepotItemId, depot.getId()));

        log.info("[Depot] 实物入库：depotId={}，depotNo={}，foundId={}（待审核），keeper={}",
                depot.getId(), depot.getDepotNo(), found.getId(), staffId);
        return DepotSaveResult.builder()
                .depotId(depot.getId())
                .depotNo(depot.getDepotNo())
                .foundItemId(found.getId())
                .status(DepotStatus.IN_STOCK)
                .statusLabel(DepotStatus.label(DepotStatus.IN_STOCK))
                .foundStatus(ItemStatus.FOUND_AUDITING)
                .foundStatusLabel(ItemStatus.foundLabel(ItemStatus.FOUND_AUDITING))
                .build();
    }

    /** 台账编号：LF + 日期 + 3 位当日序号；唯一键冲突时自增重试 */
    private void insertWithDepotNo(DepotItem depot) {
        String date = LocalDate.now().format(DEPOT_NO_DATE);
        for (int attempt = 1; attempt <= 5; attempt++) {
            long seq = this.count(Wrappers.<DepotItem>lambdaQuery()
                    .likeRight(DepotItem::getDepotNo, "LF" + date)) + attempt;
            depot.setDepotNo("LF" + date + String.format("%03d", seq));
            try {
                this.save(depot);
                return;
            } catch (DuplicateKeyException e) {
                log.warn("[Depot] 台账编号冲突，重新生成：{}", depot.getDepotNo());
            }
        }
        depot.setDepotNo("LF" + date + String.format("%03d", System.currentTimeMillis() % 1000));
        this.save(depot);
    }

    // ==================== 台账分页 ====================

    @Override
    public DepotPageVO page(DepotQuery query) {
        int pageNum = query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null || query.getPageSize() < 1 ? 10 : Math.min(query.getPageSize(), 50);
        int overdueDays = overdueDays();
        CategoryDict dict = loadCategoryDict();
        Set<Long> categoryIds = dict.expand(query.getCategoryId());

        Page<DepotItem> page = this.page(new Page<>(pageNum, pageSize),
                baseWrapper(query, categoryIds).eq(query.getStatus() != null, "status", query.getStatus())
                        .orderByDesc("id"));
        List<DepotItemVO> rows = assembleRows(page.getRecords(), dict, overdueDays);

        Map<Integer, Long> counts = new HashMap<>();
        this.listMaps(baseWrapper(query, categoryIds).select("status", "COUNT(*) AS cnt").groupBy("status"))
                .forEach(row -> counts.put(intOf(row.get("status")), longOf(row.get("cnt"))));
        // 预警口径：剩余 ≤ 7 天 ⇔ inbound_time ≤ now + 7 天 - 保管天数
        LocalDateTime warnLine = LocalDateTime.now().plusDays(WARN_DAYS).minusDays(overdueDays);
        long warnCount = this.count(baseWrapper(query, categoryIds).eq("status", DepotStatus.IN_STOCK)
                .le("inbound_time", warnLine));

        DepotPageVO vo = new DepotPageVO();
        vo.setPage(new Page<DepotItemVO>(page.getCurrent(), page.getSize(), page.getTotal()).setRecords(rows));
        vo.setStatusCounts(counts);
        vo.setWarnCount((int) warnCount);
        vo.setWarnDays(WARN_DAYS);
        vo.setOverdueDays(overdueDays);
        return vo;
    }

    /**
     * 状态之外的公共筛选（分页 / 分组计数 / 预警计数复用，避免口径漂移）
     */
    private QueryWrapper<DepotItem> baseWrapper(DepotQuery query, Set<Long> categoryIds) {
        String keyword = StringUtils.hasText(query.getKeyword()) ? query.getKeyword().trim() : null;
        // 条件参数需先取值判空（Wrapper 的值参数总是被求值，直接链上调用会在参数缺省时 NPE）
        var beginTime = query.getBeginDate() == null ? null : query.getBeginDate().atStartOfDay();
        var endTime = query.getEndDate() == null ? null : query.getEndDate().atTime(LocalTime.MAX);
        return new QueryWrapper<DepotItem>()
                .in(categoryIds != null, "category_id", categoryIds)
                .ge(beginTime != null, "inbound_time", beginTime)
                .le(endTime != null, "inbound_time", endTime)
                .and(keyword != null, w -> w.like("depot_no", keyword)
                        .or().like("item_name", keyword)
                        .or().like("storage_location", keyword));
    }

    /**
     * 行组装：关联招领状态、认领单号、申请人、逾期倒计时（在库实时计算）
     */
    private List<DepotItemVO> assembleRows(List<DepotItem> records, CategoryDict dict, int overdueDays) {
        if (records.isEmpty()) {
            return List.of();
        }
        Set<Long> foundIds = records.stream().map(DepotItem::getFoundItemId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, FoundItem> foundMap = foundIds.isEmpty() ? Map.of()
                : foundItemMapper.selectBatchIds(foundIds).stream()
                        .collect(Collectors.toMap(FoundItem::getId, f -> f, (a, b) -> a));
        // 已领出行读 depot.claim_id；在库行需要关联招领下验证通过的申请（领出登记入口）
        Set<Long> claimIds = records.stream().map(DepotItem::getClaimId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Claim> claimById = claimIds.isEmpty() ? Map.of()
                : claimMapper.selectBatchIds(claimIds).stream()
                        .collect(Collectors.toMap(Claim::getId, c -> c, (a, b) -> a));
        Map<Long, Claim> verifiedByFound = foundIds.isEmpty() ? Map.of()
                : claimMapper.selectList(Wrappers.<Claim>lambdaQuery()
                        .in(Claim::getFoundItemId, foundIds)
                        .in(Claim::getStatus, ClaimStatus.VERIFIED, ClaimStatus.RETURNED)).stream()
                        // 已通过验证的申请至多一条；若已完成归还取其一即可
                        .collect(Collectors.toMap(Claim::getFoundItemId, c -> c, (a, b) -> a));
        Set<Long> userIds = new HashSet<>();
        claimById.values().forEach(c -> userIds.add(c.getApplicantUserId()));
        verifiedByFound.values().forEach(c -> userIds.add(c.getApplicantUserId()));
        Map<Long, User> users = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                        .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));

        LocalDateTime now = LocalDateTime.now();
        return records.stream().map(depot -> {
            FoundItem found = foundMap.get(depot.getFoundItemId());
            Claim claim = depot.getStatus() == DepotStatus.OUTBOUND
                    ? claimById.get(depot.getClaimId())
                    : verifiedByFound.get(depot.getFoundItemId());
            DepotItemVO.DepotItemVOBuilder builder = DepotItemVO.builder()
                    .id(depot.getId())
                    .depotNo(depot.getDepotNo())
                    .itemName(depot.getItemName())
                    .categoryId(depot.getCategoryId())
                    .categoryName(dict.paths().get(depot.getCategoryId()))
                    .storageLocation(depot.getStorageLocation())
                    .remark(depot.getRemark())
                    .inboundTime(depot.getInboundTime())
                    .outboundTime(depot.getOutboundTime())
                    .status(depot.getStatus())
                    .statusLabel(DepotStatus.label(depot.getStatus()))
                    .foundItemId(depot.getFoundItemId())
                    .foundStatus(found == null ? null : found.getStatus())
                    .foundStatusLabel(found == null ? null : ItemStatus.foundLabel(found.getStatus()));
            List<String> images = JsonUtils.parseStringList(depot.getImages());
            builder.coverImage(images.isEmpty() ? null : images.get(0))
                    .imageCount(images.size());
            if (claim != null) {
                User applicant = users.get(claim.getApplicantUserId());
                builder.claimId(claim.getId())
                        .claimNo(claim.getClaimNo())
                        .claimantName(applicant == null ? null : applicant.getNickname());
            }
            LocalDateTime deadline = depot.getInboundTime() == null ? null
                    : depot.getInboundTime().plusDays(overdueDays);
            builder.overdueDeadline(deadline);
            if (depot.getStatus() == DepotStatus.IN_STOCK && deadline != null) {
                long remaining = Math.max(0,
                        (Duration.between(now, deadline).toHours() + 23) / 24);
                builder.overdueDays(remaining)
                        .outboundable(claim != null);
            } else if (depot.getStatus() == DepotStatus.OVERDUE && deadline != null) {
                builder.overdueDays(Math.max(0, Duration.between(deadline, now).toDays()));
            }
            return builder.build();
        }).collect(Collectors.toList());
    }

    // ==================== 领出登记 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DepotOutboundResult outbound(Long depotId, Long claimId, Long staffId) {
        requireLogin(staffId);
        DepotItem depot = this.getById(depotId);
        if (depot == null) {
            throw new CustomException("404", "台账不存在或已删除");
        }
        if (depot.getStatus() == null || depot.getStatus() != DepotStatus.IN_STOCK) {
            throw new CustomException("台账当前为「" + DepotStatus.label(
                    depot.getStatus() == null ? -1 : depot.getStatus()) + "」，仅在库实物可办理领出登记");
        }
        FoundItem found = depot.getFoundItemId() == null ? null : foundItemMapper.selectById(depot.getFoundItemId());
        Claim claim = resolveOutboundClaim(depot, found, claimId);
        if (claim == null || claim.getStatus() == null
                || (claim.getStatus() != ClaimStatus.VERIFIED && claim.getStatus() != ClaimStatus.RETURNED)) {
            throw new CustomException("该实物尚无验证通过的认领申请，不能办理领出登记");
        }
        LocalDateTime outboundTime = LocalDateTime.now();
        if (!this.update(Wrappers.<DepotItem>lambdaUpdate()
                .eq(DepotItem::getId, depot.getId())
                .eq(DepotItem::getStatus, DepotStatus.IN_STOCK)
                .set(DepotItem::getStatus, DepotStatus.OUTBOUND)
                .set(DepotItem::getOutboundTime, outboundTime)
                .set(DepotItem::getClaimId, claim.getId())
                .set(DepotItem::getUpdateTime, outboundTime))) {
            throw new CustomException("台账状态已变化，请刷新后重试");
        }

        String title = found == null ? depot.getItemName()
                : displayTitle(found.getTitle(), categoryService.isSensitive(found.getCategoryId()));
        notificationService.send(claim.getApplicantUserId(), NotifyType.RETURN, "实物已办理领出登记",
                "您认领的「" + title + "」已由失物招领处办理领出登记（台账编号 " + depot.getDepotNo()
                        + "），请记得在认领中心完成归还双确认。", BIZ_TYPE_CLAIM, claim.getId());
        log.info("[Depot] 领出登记：depotId={}，depotNo={}，claimId={}，claimNo={}，operator={}",
                depot.getId(), depot.getDepotNo(), claim.getId(), claim.getClaimNo(), staffId);
        return DepotOutboundResult.builder()
                .depotId(depot.getId())
                .depotNo(depot.getDepotNo())
                .claimId(claim.getId())
                .claimNo(claim.getClaimNo())
                .outboundTime(outboundTime)
                .status(DepotStatus.OUTBOUND)
                .statusLabel(DepotStatus.label(DepotStatus.OUTBOUND))
                .build();
    }

    /** 领出认领申请解析：显式指定时校验归属，为空时自动取关联招领下验证通过的申请 */
    private Claim resolveOutboundClaim(DepotItem depot, FoundItem found, Long claimId) {
        if (claimId != null) {
            Claim claim = claimMapper.selectById(claimId);
            if (claim == null || depot.getFoundItemId() == null
                    || !depot.getFoundItemId().equals(claim.getFoundItemId())) {
                throw new CustomException("认领申请与该台账关联的招领信息不匹配");
            }
            return claim;
        }
        if (found == null) {
            return null;
        }
        return claimMapper.selectOne(Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getFoundItemId, found.getId())
                .in(Claim::getStatus, ClaimStatus.VERIFIED, ClaimStatus.RETURNED)
                .orderByAsc(Claim::getId)
                .last("LIMIT 1"), false);
    }

    // ==================== 逾期处理 ====================

    /** 每日 0 点扫描（cron 见 yml project.depot.overdue-cron，测试用手动触发接口） */
    @Scheduled(cron = "${project.depot.overdue-cron:0 0 0 * * ?}")
    public void scheduledOverdueScan() {
        int processed = overdueScan();
        if (processed > 0) {
            log.info("[Depot] 定时逾期扫描完成，本轮转逾期上交 {} 条", processed);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int overdueScan() {
        int overdueDays = overdueDays();
        LocalDateTime deadline = LocalDateTime.now().minusDays(overdueDays);
        List<DepotItem> overdues = this.list(Wrappers.<DepotItem>lambdaQuery()
                .eq(DepotItem::getStatus, DepotStatus.IN_STOCK)
                .le(DepotItem::getInboundTime, deadline)
                .last("LIMIT " + SCAN_BATCH_LIMIT));
        if (overdues.isEmpty()) {
            return 0;
        }
        int processed = 0;
        for (DepotItem depot : overdues) {
            if (markOverdue(depot)) {
                processed++;
            }
        }
        log.info("[Depot] 逾期扫描：保管阈值 {} 天，命中 {} 条，转逾期上交 {} 条",
                overdueDays, overdues.size(), processed);
        return processed;
    }

    /** 单条转逾期：台账乐观更新 + 关联招领关闭 + 待验证申请关闭并通知（同一事务内） */
    private boolean markOverdue(DepotItem depot) {
        if (!this.update(Wrappers.<DepotItem>lambdaUpdate()
                .eq(DepotItem::getId, depot.getId())
                .eq(DepotItem::getStatus, DepotStatus.IN_STOCK)
                .set(DepotItem::getStatus, DepotStatus.OVERDUE)
                .set(DepotItem::getUpdateTime, LocalDateTime.now()))) {
            return false;
        }
        if (depot.getFoundItemId() == null) {
            return true;
        }
        FoundItem found = foundItemMapper.selectById(depot.getFoundItemId());
        if (found == null) {
            return true;
        }
        foundItemMapper.update(null, Wrappers.<FoundItem>lambdaUpdate()
                .eq(FoundItem::getId, found.getId())
                .in(FoundItem::getStatus, ItemStatus.FOUND_AUDITING, ItemStatus.FOUND_OPEN, ItemStatus.FOUND_CLAIMING)
                .set(FoundItem::getStatus, ItemStatus.FOUND_CLOSED)
                .set(FoundItem::getCloseReason, CLOSE_REASON_OVERDUE)
                .set(FoundItem::getUpdateTime, LocalDateTime.now()));

        List<Claim> pendings = claimMapper.selectList(Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getFoundItemId, found.getId())
                .eq(Claim::getStatus, ClaimStatus.PENDING));
        if (!pendings.isEmpty()) {
            claimMapper.update(null, Wrappers.<Claim>lambdaUpdate()
                    .eq(Claim::getFoundItemId, found.getId())
                    .eq(Claim::getStatus, ClaimStatus.PENDING)
                    .set(Claim::getStatus, ClaimStatus.CLOSED)
                    .set(Claim::getRejectReason, CLOSE_REASON_OVERDUE)
                    .set(Claim::getUpdateTime, LocalDateTime.now()));
            String title = displayTitle(found.getTitle(), categoryService.isSensitive(found.getCategoryId()));
            pendings.forEach(claim -> notificationService.send(claim.getApplicantUserId(), NotifyType.CLAIM,
                    "认领申请已关闭",
                    "您申请认领的「" + title + "」已超过保管期限上交处理，申请自动关闭（"
                            + CLOSE_REASON_OVERDUE + "）。如有疑问请到失物招领处咨询。",
                    BIZ_TYPE_CLAIM, claim.getId()));
        }
        log.info("[Depot] 台账转逾期上交：depotId={}，depotNo={}，foundId={}→已关闭，关闭待验证申请 {} 条",
                depot.getId(), depot.getDepotNo(), found.getId(), pendings.size());
        return true;
    }

    // ==================== Excel 导出 ====================

    @Override
    public byte[] exportLedger(DepotQuery query) {
        int overdueDays = overdueDays();
        CategoryDict dict = loadCategoryDict();
        List<DepotItem> records = this.list(baseWrapper(query, dict.expand(query.getCategoryId()))
                .eq(query.getStatus() != null, "status", query.getStatus())
                .orderByDesc("id")
                .last("LIMIT " + EXPORT_LIMIT));
        LocalDateTime now = LocalDateTime.now();
        List<List<String>> rows = records.stream().map(depot -> {
            LocalDateTime deadline = depot.getInboundTime() == null ? null
                    : depot.getInboundTime().plusDays(overdueDays);
            return List.of(
                    depot.getDepotNo(),
                    depot.getItemName(),
                    dict.paths().get(depot.getCategoryId()),
                    depot.getStorageLocation(),
                    formatTime(depot.getInboundTime()),
                    formatTime(depot.getOutboundTime()),
                    DepotStatus.label(depot.getStatus() == null ? -1 : depot.getStatus()),
                    overdueText(depot, deadline, now));
        }).collect(Collectors.toList());
        return ExcelUtils.build("实物台账",
                List.of("台账编号", "物品名称", "物品类别", "保管位置", "入库时间", "领出时间", "状态", "逾期剩余天数"),
                rows);
    }

    /** 逾期列文案：在库=剩余天数（0 为已到期）；逾期=已超期天数；已领出不适用 */
    private String overdueText(DepotItem depot, LocalDateTime deadline, LocalDateTime now) {
        if (depot.getStatus() == null || deadline == null) {
            return "";
        }
        if (depot.getStatus() == DepotStatus.IN_STOCK) {
            long remaining = Math.max(0, (Duration.between(now, deadline).toHours() + 23) / 24);
            return remaining > 0 ? "剩余 " + remaining + " 天" : "已到期";
        }
        if (depot.getStatus() == DepotStatus.OVERDUE) {
            return "已超期 " + Math.max(0, Duration.between(deadline, now).toDays()) + " 天";
        }
        return "—";
    }

    @Override
    public byte[] exportClaims(DepotClaimQuery query) {
        Set<Long> scopeFoundIds = staffScopeFoundIds();
        Map<Long, FoundItem> foundMap = scopeFoundIds.isEmpty() ? Map.of()
                : foundItemMapper.selectBatchIds(scopeFoundIds).stream()
                        .collect(Collectors.toMap(FoundItem::getId, f -> f, (a, b) -> a));
        String keyword = StringUtils.hasText(query.getKeyword()) ? query.getKeyword().trim() : null;
        var claimBegin = query.getBeginDate() == null ? null : query.getBeginDate().atStartOfDay();
        var claimEnd = query.getEndDate() == null ? null : query.getEndDate().atTime(LocalTime.MAX);
        List<Claim> claims = scopeFoundIds.isEmpty() ? List.of()
                : claimMapper.selectList(Wrappers.<Claim>lambdaQuery()
                        .in(Claim::getFoundItemId, scopeFoundIds)
                        .eq(query.getStatus() != null, Claim::getStatus, query.getStatus())
                        .ge(claimBegin != null, Claim::getCreateTime, claimBegin)
                        .le(claimEnd != null, Claim::getCreateTime, claimEnd)
                        .orderByDesc(Claim::getId)
                        .last("LIMIT " + EXPORT_LIMIT));
        List<Long> userIds = new ArrayList<>(foundMap.values().stream()
                .map(FoundItem::getUserId).collect(Collectors.toList()));
        claims.forEach(claim -> {
            userIds.add(claim.getApplicantUserId());
            if (claim.getVerifierUserId() != null) userIds.add(claim.getVerifierUserId());
        });
        Map<Long, User> users = loadUsers(userIds);
        // 申请人昵称与物品名不在 claim 表上，关键词在内存过滤（导出量有上限，可控）
        List<List<String>> rows = claims.stream()
                .filter(claim -> keyword == null || matchKeyword(claim, foundMap.get(claim.getFoundItemId()), users, keyword))
                .map(claim -> {
                    FoundItem found = foundMap.get(claim.getFoundItemId());
                    User applicant = users.get(claim.getApplicantUserId());
                    User verifier = users.get(claim.getVerifierUserId());
                    return List.of(
                            claim.getClaimNo(),
                            found == null ? "" : found.getTitle(),
                            applicant == null ? "" : applicant.getNickname(),
                            brief(claim.getFeatureDesc()),
                            ClaimStatus.label(claim.getStatus() == null ? -1 : claim.getStatus()),
                            verifier == null ? "" : verifier.getNickname(),
                            verifyTypeLabel(claim.getVerifyType()),
                            formatTime(claim.getCreateTime()),
                            formatTime(claim.getVerifyTime()));
                })
                .collect(Collectors.toList());
        return ExcelUtils.build("认领记录",
                List.of("认领单号", "物品名称", "申请人", "描述摘要", "状态", "审核人", "核验方式", "申请时间", "审核时间"),
                rows);
    }

    private boolean matchKeyword(Claim claim, FoundItem found, Map<Long, User> users, String keyword) {
        if (claim.getClaimNo() != null && claim.getClaimNo().contains(keyword)) {
            return true;
        }
        User applicant = users.get(claim.getApplicantUserId());
        if (applicant != null && applicant.getNickname() != null && applicant.getNickname().contains(keyword)) {
            return true;
        }
        return found != null && found.getTitle() != null && found.getTitle().contains(keyword);
    }

    /** staff 数据范围：招领处代管（source=staff）+ 证件卡类（category.sensitive=1） */
    private Set<Long> staffScopeFoundIds() {
        Set<Long> sensitiveIds = categoryService.list().stream()
                .filter(c -> c.getSensitive() != null && c.getSensitive() == 1)
                .map(Category::getId).collect(Collectors.toSet());
        if (sensitiveIds.isEmpty()) {
            return foundItemMapper.selectList(Wrappers.<FoundItem>lambdaQuery()
                            .select(FoundItem::getId).eq(FoundItem::getSource, SOURCE_STAFF)).stream()
                    .map(FoundItem::getId).collect(Collectors.toSet());
        }
        return foundItemMapper.selectList(Wrappers.<FoundItem>lambdaQuery()
                        .select(FoundItem::getId)
                        .and(w -> w.eq(FoundItem::getSource, SOURCE_STAFF)
                                .or().in(FoundItem::getCategoryId, sensitiveIds))).stream()
                .map(FoundItem::getId).collect(Collectors.toSet());
    }

    // ==================== 字典与工具 ====================

    /** 保管天数实时读取（管理端改配置后下一次计算即生效） */
    private int overdueDays() {
        return sysConfigService.getIntValue(SysConfigServiceImpl.KEY_DEPOT_OVERDUE_DAYS, 90);
    }

    /** 分类字典：全路径（大类-子类）+ 大类归并子类展开 */
    private CategoryDict loadCategoryDict() {
        List<Category> all = categoryService.list();
        Map<Long, Category> byId = all.stream()
                .collect(Collectors.toMap(Category::getId, c -> c, (a, b) -> a));
        Map<Long, String> paths = new HashMap<>();
        Map<Long, List<Long>> children = new HashMap<>();
        for (Category category : all) {
            Category parent = category.getParentId() == null || category.getParentId() == 0
                    ? null : byId.get(category.getParentId());
            if (parent == null) {
                paths.put(category.getId(), category.getName());
            } else {
                paths.put(category.getId(), parent.getName() + "-" + category.getName());
                children.computeIfAbsent(parent.getId(), k -> new ArrayList<>()).add(category.getId());
            }
        }
        return new CategoryDict(paths, children);
    }

    private void checkCategory(Long categoryId) {
        Category category = categoryService.getById(categoryId);
        if (category == null || category.getStatus() == null || category.getStatus() != 1) {
            throw new CustomException("所选分类不存在或已停用，请重新选择");
        }
    }

    private void checkLocation(Long locationId) {
        Location location = locationService.getById(locationId);
        if (location == null || location.getStatus() == null || location.getStatus() != 1) {
            throw new CustomException("所选地点不存在或已停用，请重新选择");
        }
    }

    private List<String> cleanImages(List<String> images) {
        if (images == null || images.isEmpty()) {
            return List.of();
        }
        List<String> cleaned = images.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .collect(Collectors.toList());
        if (cleaned.size() > MAX_IMAGES) {
            throw new CustomException("最多上传 " + MAX_IMAGES + " 张照片");
        }
        if (cleaned.stream().anyMatch(url -> url.length() > IMAGE_URL_MAX)) {
            throw new CustomException("存在无效的图片地址");
        }
        return cleaned;
    }

    private Map<Long, User> loadUsers(List<Long> userIds) {
        Set<Long> ids = userIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));
    }

    private void requireLogin(Long userId) {
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
    }

    /** 证件卡类标题对非 staff 展示侧脱敏（通知文案使用，库中存原文） */
    private String displayTitle(String text, boolean sensitive) {
        return text == null ? null : (sensitive ? SensitiveUtils.maskText(text) : text);
    }

    private String verifyTypeLabel(String verifyType) {
        if (VERIFY_TYPE_CREDENTIAL.equals(verifyType)) {
            return "证件核验";
        }
        if (VERIFY_TYPE_FEATURE.equals(verifyType)) {
            return "特征描述核验";
        }
        return verifyType == null ? "" : verifyType;
    }

    private String brief(String text) {
        if (!StringUtils.hasText(text)) {
            return "";
        }
        String value = text.trim();
        return value.length() > SUMMARY_LIMIT ? value.substring(0, SUMMARY_LIMIT) + "…" : value;
    }

    private String formatTime(LocalDateTime time) {
        return time == null ? "" : EXCEL_TIME.format(time);
    }

    private int intOf(Object value) {
        return value == null ? 0 : Integer.parseInt(String.valueOf(value));
    }

    private long longOf(Object value) {
        return value == null ? 0L : Long.parseLong(String.valueOf(value));
    }

    private record CategoryDict(Map<Long, String> paths, Map<Long, List<Long>> children) {

        /** 分类筛选展开：大类归并全部子类与自身，子类精确匹配 */
        private Set<Long> expand(Long categoryId) {
            if (categoryId == null) {
                return null;
            }
            Set<Long> ids = new HashSet<>();
            ids.add(categoryId);
            ids.addAll(children.getOrDefault(categoryId, List.of()));
            return ids;
        }
    }
}
