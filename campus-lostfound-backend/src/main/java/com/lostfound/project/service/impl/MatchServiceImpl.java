package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.lostfound.project.common.ItemStatus;
import com.lostfound.project.common.MatchStatus;
import com.lostfound.project.common.NotifyType;
import com.lostfound.project.config.AsyncConfig;
import com.lostfound.project.dto.MatchAnalyzeResult;
import com.lostfound.project.dto.MatchAnchorGroupVO;
import com.lostfound.project.dto.MatchCandidate;
import com.lostfound.project.dto.MatchItemSummary;
import com.lostfound.project.dto.MatchRecordVO;
import com.lostfound.project.dto.MatchRecordsVO;
import com.lostfound.project.dto.MatchScoreResult;
import com.lostfound.project.entity.Category;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.Location;
import com.lostfound.project.entity.LostItem;
import com.lostfound.project.entity.MatchRecord;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.mapper.FoundItemMapper;
import com.lostfound.project.mapper.LostItemMapper;
import com.lostfound.project.mapper.MatchRecordMapper;
import com.lostfound.project.service.CategoryService;
import com.lostfound.project.service.LocationService;
import com.lostfound.project.service.MatchAiService;
import com.lostfound.project.service.MatchProgressListener;
import com.lostfound.project.service.MatchRuleService;
import com.lostfound.project.service.MatchService;
import com.lostfound.project.service.NotificationService;
import com.lostfound.project.service.SysConfigService;
import com.lostfound.project.utils.JsonUtils;
import com.lostfound.project.utils.SensitiveUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * AI 智能匹配编排实现（链路 B 第三步）
 * 初筛 → 逐对打分 → match_record 落库；(found_item_id, lost_item_id) 唯一，
 * 已完成记录直接复用不再调模型；单对失败仅留痕（status 停留待分析 + error_msg）不中断其余候选；
 * 打分成功且总分 ≥ sys_config match.push.threshold 时经 NotificationService 双发（寻物用户 + 拾获方，落库 + WS 实时推送）
 */
@Slf4j
@Service
public class MatchServiceImpl implements MatchService {

    public static final String TYPE_FOUND = "found";
    public static final String TYPE_LOST = "lost";

    /** 单对 AI 打分超时（秒）：超时留痕跳过，不阻塞其余候选 */
    private static final long PAIR_TIMEOUT_SECONDS = 60;
    private static final int DEFAULT_PUSH_THRESHOLD = 75;

    /** 我的匹配列表排序：已完成优先按总分降序，待分析（含失败待重试）排最后 */
    private static final Comparator<MatchRecord> RECORD_ORDER = Comparator
            .comparing(MatchRecord::getTotalScore, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(MatchRecord::getAnalyzeTime, Comparator.nullsLast(Comparator.reverseOrder()));

    private final MatchRuleService matchRuleService;
    private final MatchAiService matchAiService;
    private final MatchRecordMapper matchRecordMapper;
    private final FoundItemMapper foundItemMapper;
    private final LostItemMapper lostItemMapper;
    private final NotificationService notificationService;
    private final SysConfigService sysConfigService;
    private final CategoryService categoryService;
    private final LocationService locationService;
    private final ThreadPoolTaskExecutor matchExecutor;

    public MatchServiceImpl(MatchRuleService matchRuleService, MatchAiService matchAiService,
                            MatchRecordMapper matchRecordMapper, FoundItemMapper foundItemMapper,
                            LostItemMapper lostItemMapper, NotificationService notificationService,
                            SysConfigService sysConfigService, CategoryService categoryService,
                            LocationService locationService,
                            @Qualifier(AsyncConfig.MATCH_EXECUTOR) ThreadPoolTaskExecutor matchExecutor) {
        this.matchRuleService = matchRuleService;
        this.matchAiService = matchAiService;
        this.matchRecordMapper = matchRecordMapper;
        this.foundItemMapper = foundItemMapper;
        this.lostItemMapper = lostItemMapper;
        this.notificationService = notificationService;
        this.sysConfigService = sysConfigService;
        this.categoryService = categoryService;
        this.locationService = locationService;
        this.matchExecutor = matchExecutor;
    }

    // ==================== 审核通过触发的异步自动匹配 ====================

    /**
     * matchExecutor 异步执行：初筛 → 并发逐对打分（单对 60s 超时）→ 落库 → 阈值通知；
     * 全程 try-catch 包裹，任何异常只记日志，不阻塞审核主流程
     */
    @Async(AsyncConfig.MATCH_EXECUTOR)
    @Override
    public void autoMatchAsync(Long itemId, String type) {
        try {
            runAutoMatch(itemId, type);
        } catch (Exception e) {
            log.error("[Match] 自动匹配执行异常（不影响审核主流程）：type={}，itemId={}", type, itemId, e);
        }
    }

    private void runAutoMatch(Long itemId, String type) {
        long start = System.currentTimeMillis();
        boolean lostSide = TYPE_LOST.equals(type);
        if (itemId == null || !(lostSide || TYPE_FOUND.equals(type))) {
            log.warn("[Match] 自动匹配参数非法：type={}，itemId={}", type, itemId);
            return;
        }

        List<MatchCandidate> candidates = lostSide
                ? retrieveLostAnchorCandidates(itemId)
                : retrieveFoundAnchorCandidates(itemId);
        log.info("[Match] 自动匹配开始：type={}，itemId={}，候选 {} 条，线程 {}",
                type, itemId, candidates.size(), Thread.currentThread().getName());
        if (candidates.isEmpty()) {
            log.info("[Match] 自动匹配完成（无候选）：type={}，itemId={}，耗时 {}ms",
                    type, itemId, System.currentTimeMillis() - start);
            return;
        }

        AtomicInteger scored = new AtomicInteger();
        AtomicInteger reused = new AtomicInteger();
        List<CompletableFuture<Void>> futures = new ArrayList<>();
        for (MatchCandidate candidate : candidates) {
            FoundItem found = candidate.getFoundItem();
            LostItem lost = candidate.getLostItem();
            if (found == null || lost == null) {
                log.warn("[Match] 自动匹配候选缺少物品实体被跳过：type={}，itemId={}", type, itemId);
                continue;
            }
            futures.add(CompletableFuture
                    .runAsync(() -> {
                        PairOutcome outcome = analyzePair(found, lost);
                        if (outcome.reused()) {
                            reused.incrementAndGet();
                        } else {
                            scored.incrementAndGet();
                        }
                    }, matchExecutor)
                    .orTimeout(PAIR_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .exceptionally(ex -> {
                        recordPairFailure(found.getId(), lost.getId(), describePairFailure(ex));
                        return null;
                    }));
        }
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        log.info("[Match] 自动匹配完成：type={}，itemId={}，候选 {} 条，新打分 {} 条，复用 {} 条，耗时 {}ms，线程 {}",
                type, itemId, candidates.size(), scored.get(), reused.get(),
                System.currentTimeMillis() - start, Thread.currentThread().getName());
    }

    private List<MatchCandidate> retrieveFoundAnchorCandidates(Long itemId) {
        FoundItem anchor = foundItemMapper.selectById(itemId);
        if (anchor == null) {
            log.info("[Match] 自动匹配终止（招领不存在或已删除）：itemId={}", itemId);
            return List.of();
        }
        // 规则初筛的候选只携带对方侧物品，锚定实体在此补挂，保证 analyzePair 拿到完整对
        return matchRuleService.findLostCandidates(anchor).stream()
                .peek(candidate -> candidate.setFoundItem(anchor))
                .toList();
    }

    private List<MatchCandidate> retrieveLostAnchorCandidates(Long itemId) {
        LostItem anchor = lostItemMapper.selectById(itemId);
        if (anchor == null) {
            log.info("[Match] 自动匹配终止（寻物不存在或已删除）：itemId={}", itemId);
            return List.of();
        }
        return matchRuleService.findFoundCandidates(anchor).stream()
                .peek(candidate -> candidate.setLostItem(anchor))
                .toList();
    }

    private String describePairFailure(Throwable ex) {
        Throwable cause = ex instanceof CompletionException && ex.getCause() != null ? ex.getCause() : ex;
        if (cause instanceof TimeoutException) {
            log.warn("[Match] 单对分析超时（{}s）", PAIR_TIMEOUT_SECONDS);
            return "单对分析超时（" + PAIR_TIMEOUT_SECONDS + " 秒），已跳过，可稍后重新分析";
        }
        log.error("[Match] 单对分析异常", cause);
        String message = cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
        return "自动匹配异常：" + (message.length() > 460 ? message.substring(0, 460) + "…" : message);
    }

    /** 超时/异常留痕：失败对写/更新待分析记录（status=0 + error_msg 可重试）；已有成功结果则保留不动 */
    private void recordPairFailure(Long foundItemId, Long lostItemId, String errorMsg) {
        try {
            MatchRecord existing = matchRecordMapper.selectOne(Wrappers.<MatchRecord>lambdaQuery()
                    .eq(MatchRecord::getFoundItemId, foundItemId)
                    .eq(MatchRecord::getLostItemId, lostItemId));
            if (existing != null && existing.getStatus() != null
                    && existing.getStatus() == MatchStatus.COMPLETED) {
                return;
            }
            MatchRecord record = existing != null ? existing : new MatchRecord();
            record.setFoundItemId(foundItemId);
            record.setLostItemId(lostItemId);
            record.setStatus(MatchStatus.PENDING);
            record.setErrorMsg(errorMsg);
            if (existing == null) {
                record.setDeleted(0);
                matchRecordMapper.insert(record);
            } else {
                matchRecordMapper.updateById(record);
            }
        } catch (Exception e) {
            log.error("[Match] 匹配失败留痕落库异常：foundId={}，lostId={}", foundItemId, lostItemId, e);
        }
    }

    // ==================== 手动分析（详情页 SSE 驱动） ====================

    @Override
    public MatchAnalyzeResult analyzeFound(Long foundItemId, MatchProgressListener listener) {
        FoundItem anchor = foundItemMapper.selectById(foundItemId);
        if (anchor == null) {
            throw new CustomException("404", "招领信息不存在或已删除");
        }
        return analyze(TYPE_FOUND, anchor.getId(), () -> matchRuleService.findLostCandidates(anchor).stream()
                .peek(candidate -> candidate.setFoundItem(anchor))
                .toList(), listener);
    }

    @Override
    public MatchAnalyzeResult analyzeLost(Long lostItemId, MatchProgressListener listener) {
        LostItem anchor = lostItemMapper.selectById(lostItemId);
        if (anchor == null) {
            throw new CustomException("404", "寻物启事不存在或已删除");
        }
        return analyze(TYPE_LOST, anchor.getId(), () -> matchRuleService.findFoundCandidates(anchor).stream()
                .peek(candidate -> candidate.setLostItem(anchor))
                .toList(), listener);
    }

    private MatchAnalyzeResult analyze(String anchorType, Long anchorId,
                                       Supplier<List<MatchCandidate>> retriever, MatchProgressListener listener) {
        MatchProgressListener progress = listener != null ? listener : MatchProgressListener.NOOP;
        MatchAnalyzeResult result = new MatchAnalyzeResult();
        result.setAnchorType(anchorType);
        result.setAnchorId(anchorId);

        long start = System.currentTimeMillis();
        progress.onStage(MatchProgressListener.STAGE_RETRIEVE, "检索候选信息");
        List<MatchCandidate> candidates = retriever.get();
        result.setCandidateCount(candidates.size());
        progress.onRetrieved(candidates.size());
        if (candidates.isEmpty()) {
            progress.onStage(MatchProgressListener.STAGE_DONE, "暂无候选");
            log.info("[Match] 分析完成：{}#{} 无候选，耗时 {}ms", anchorType, anchorId, System.currentTimeMillis() - start);
            return result;
        }

        progress.onStage(MatchProgressListener.STAGE_COMPARE, "AI 比对物品特征");
        for (int index = 0; index < candidates.size(); index++) {
            FoundItem found = candidates.get(index).getFoundItem();
            LostItem lost = candidates.get(index).getLostItem();
            if (found != null && lost != null) {
                try {
                    PairOutcome outcome = analyzePair(found, lost);
                    if (outcome.reused()) {
                        result.setReusedCount(result.getReusedCount() + 1);
                    } else {
                        result.setScoredCount(result.getScoredCount() + 1);
                    }
                    result.getRecords().add(outcome.record());
                    progress.onRecord(outcome.record());
                } catch (Exception e) {
                    // 单对落库异常仅记日志，不中断其余候选对比
                    log.error("[Match] 候选对处理异常：foundId={}，lostId={}", found.getId(), lost.getId(), e);
                }
            } else {
                // 正常不会走到（锚定实体已在入口补挂）；保留兜底避免静默吞候选
                log.warn("[Match] 候选对缺少物品实体被跳过：anchorType={}，anchorId={}，index={}",
                        anchorType, anchorId, index);
            }
            progress.onCompareProgress(index + 1, candidates.size());
        }
        progress.onStage(MatchProgressListener.STAGE_DONE,
                "分析完成：" + result.getRecords().size() + " 条候选，复用 " + result.getReusedCount() + " 条");
        log.info("[Match] 分析完成：{}#{}，候选 {} 条，新打分 {} 条，复用 {} 条，总耗时 {}ms",
                anchorType, anchorId, candidates.size(), result.getScoredCount(), result.getReusedCount(),
                System.currentTimeMillis() - start);
        return result;
    }

    /**
     * 单个候选对：已完成记录直接复用；未完成/首次分析调模型并落库
     * （成功 status 0→1；失败停留 0 记 error_msg）；并发分析同一对时转为更新避免唯一键冲突
     */
    private PairOutcome analyzePair(FoundItem found, LostItem lost) {
        MatchRecord existing = selectPairRecord(found.getId(), lost.getId());
        if (existing != null && existing.getStatus() != null && existing.getStatus() == MatchStatus.COMPLETED) {
            log.info("[Match] 复用已完成匹配记录：recordId={}，foundId={}，lostId={}，totalScore={}",
                    existing.getId(), found.getId(), lost.getId(), existing.getTotalScore());
            return new PairOutcome(existing, true);
        }

        MatchScoreResult score = matchAiService.score(found, lost);
        MatchRecord record = existing != null ? existing : new MatchRecord();
        record.setFoundItemId(found.getId());
        record.setLostItemId(lost.getId());
        record.setModel(score.getModel());
        record.setDuration(score.getDurationMs());
        if (existing == null) {
            record.setDeleted(0);
        }
        if (score.isSuccess()) {
            record.setStatus(MatchStatus.COMPLETED);
            record.setTotalScore(score.getTotalScore());
            record.setDimensionScores(JsonUtils.toJson(score.getScores()));
            record.setReasons(JsonUtils.toJson(score.getReasons()));
            record.setDoubts(JsonUtils.toJson(score.getDoubts()));
            record.setAnalyzeTime(LocalDateTime.now());
            record.setErrorMsg(null);
        } else {
            record.setStatus(MatchStatus.PENDING);
            record.setTotalScore(null);
            record.setDimensionScores(null);
            record.setReasons(null);
            record.setDoubts(null);
            record.setAnalyzeTime(null);
            record.setErrorMsg(score.getErrorMsg());
        }

        boolean completedByOther = false;
        if (existing == null) {
            try {
                matchRecordMapper.insert(record);
            } catch (DuplicateKeyException e) {
                // 自动匹配与手动分析并发命中同一候选对：转为更新，保留后完成一侧的结果
                MatchRecord concurrent = selectPairRecord(found.getId(), lost.getId());
                if (concurrent == null) {
                    throw e;
                }
                completedByOther = concurrent.getStatus() != null
                        && concurrent.getStatus() == MatchStatus.COMPLETED;
                record.setId(concurrent.getId());
                matchRecordMapper.updateById(record);
                log.info("[Match] 并发分析同一候选对，合并为更新：recordId={}，foundId={}，lostId={}",
                        record.getId(), found.getId(), lost.getId());
            }
        } else {
            matchRecordMapper.updateById(record);
        }

        if (score.isSuccess()) {
            pushMatchHitNotifications(record, found, lost, completedByOther);
        }
        return new PairOutcome(record, false);
    }

    private MatchRecord selectPairRecord(Long foundItemId, Long lostItemId) {
        return matchRecordMapper.selectOne(Wrappers.<MatchRecord>lambdaQuery()
                .eq(MatchRecord::getFoundItemId, foundItemId)
                .eq(MatchRecord::getLostItemId, lostItemId));
    }

    // ==================== 阈值命中通知（NotificationService 落库 + WS 实时推送） ====================

    private void pushMatchHitNotifications(MatchRecord record, FoundItem found, LostItem lost,
                                           boolean completedByOther) {
        Integer total = record.getTotalScore();
        if (total == null || completedByOther) {
            return;
        }
        int threshold = sysConfigService.getIntValue(
                SysConfigServiceImpl.KEY_MATCH_PUSH_THRESHOLD, DEFAULT_PUSH_THRESHOLD);
        if (total < threshold) {
            return;
        }
        String foundTitle = displayTitle(found.getTitle(), found.getCategoryId(), false);
        String lostTitle = displayTitle(lost.getTitle(), lost.getCategoryId(), true);
        String scoreLine = "AI 匹配度 " + total + " 分（推送阈值 " + threshold + " 分）";
        // 失主 → 跳转对方招领详情，便于核实特征并发起认领
        notificationService.send(lost.getUserId(), NotifyType.MATCH, "匹配命中提醒",
                "您发布的寻物启事「" + lostTitle + "」与拾获招领「" + foundTitle + "」" + scoreLine
                        + "，请查看匹配报告并核实认领。",
                TYPE_FOUND, found.getId());
        // 拾获方 → 跳转对方寻物详情，留意失主的认领申请
        notificationService.send(found.getUserId(), NotifyType.MATCH, "匹配命中提醒",
                "您发布的招领信息「" + foundTitle + "」与寻物启事「" + lostTitle + "」" + scoreLine
                        + "，请留意失主的认领申请。",
                TYPE_LOST, lost.getId());
        log.info("[Match] 阈值命中通知已发送：recordId={}，totalScore={}，threshold={}，lostUserId={}，foundUserId={}",
                record.getId(), total, threshold, lost.getUserId(), found.getUserId());
    }

    private String displayTitle(String title, Long categoryId, boolean lostItem) {
        if (title == null) {
            return "";
        }
        return categoryService.isSensitive(categoryId)
                ? SensitiveUtils.publicCredentialTitle(categoryService.buildFullPath(categoryId), lostItem) : title;
    }

    // ==================== 视图组装（SSE result 与"我的匹配"共用口径） ====================

    @Override
    public MatchRecordVO buildRecordView(MatchRecord record, String anchorType) {
        if (record == null) {
            return null;
        }
        FoundItem found = foundItemMapper.selectById(record.getFoundItemId());
        LostItem lost = lostItemMapper.selectById(record.getLostItemId());
        return assemble(record, anchorType, found, lost, loadMatchDict());
    }

    @Override
    public MatchRecordsVO myRecords(Long userId) {
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
        MatchRecordsVO vo = new MatchRecordsVO();
        vo.setPushThreshold(sysConfigService.getIntValue(
                SysConfigServiceImpl.KEY_MATCH_PUSH_THRESHOLD, DEFAULT_PUSH_THRESHOLD));

        List<FoundItem> myFound = foundItemMapper.selectList(Wrappers.<FoundItem>lambdaQuery()
                .eq(FoundItem::getUserId, userId).orderByDesc(FoundItem::getId));
        List<LostItem> myLost = lostItemMapper.selectList(Wrappers.<LostItem>lambdaQuery()
                .eq(LostItem::getUserId, userId).orderByDesc(LostItem::getId));
        if (myFound.isEmpty() && myLost.isEmpty()) {
            return vo;
        }

        Set<Long> foundIds = myFound.stream().map(FoundItem::getId).collect(Collectors.toSet());
        Set<Long> lostIds = myLost.stream().map(LostItem::getId).collect(Collectors.toSet());
        List<MatchRecord> records = selectMyRecords(foundIds, lostIds);
        records.sort(RECORD_ORDER);

        Map<Long, FoundItem> foundMap = batchFound(records);
        Map<Long, LostItem> lostMap = batchLost(records);
        MatchDict dict = loadMatchDict();
        vo.setLostGroups(buildLostGroups(myLost, records, foundMap, dict));
        vo.setFoundGroups(buildFoundGroups(myFound, records, lostMap, dict));
        return vo;
    }

    private List<MatchRecord> selectMyRecords(Set<Long> foundIds, Set<Long> lostIds) {
        if (foundIds.isEmpty()) {
            return matchRecordMapper.selectList(Wrappers.<MatchRecord>lambdaQuery()
                    .in(MatchRecord::getLostItemId, lostIds));
        }
        if (lostIds.isEmpty()) {
            return matchRecordMapper.selectList(Wrappers.<MatchRecord>lambdaQuery()
                    .in(MatchRecord::getFoundItemId, foundIds));
        }
        return matchRecordMapper.selectList(Wrappers.<MatchRecord>lambdaQuery()
                .and(w -> w.in(MatchRecord::getFoundItemId, foundIds)
                        .or().in(MatchRecord::getLostItemId, lostIds)));
    }

    private Map<Long, FoundItem> batchFound(List<MatchRecord> records) {
        Set<Long> ids = records.stream().map(MatchRecord::getFoundItemId).collect(Collectors.toSet());
        return ids.isEmpty() ? Map.of() : foundItemMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(FoundItem::getId, f -> f, (a, b) -> a));
    }

    private Map<Long, LostItem> batchLost(List<MatchRecord> records) {
        Set<Long> ids = records.stream().map(MatchRecord::getLostItemId).collect(Collectors.toSet());
        return ids.isEmpty() ? Map.of() : lostItemMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(LostItem::getId, l -> l, (a, b) -> a));
    }

    private List<MatchAnchorGroupVO> buildLostGroups(List<LostItem> anchors, List<MatchRecord> records,
                                                     Map<Long, FoundItem> counterpartMap, MatchDict dict) {
        Map<Long, List<MatchRecord>> byAnchor = records.stream()
                .collect(Collectors.groupingBy(MatchRecord::getLostItemId));
        List<MatchAnchorGroupVO> groups = new ArrayList<>();
        for (LostItem anchor : anchors) {
            List<MatchRecord> list = byAnchor.get(anchor.getId());
            if (list == null || list.isEmpty()) {
                continue;
            }
            MatchAnchorGroupVO group = new MatchAnchorGroupVO();
            group.setAnchor(summarizeLost(anchor, dict));
            group.setRecords(list.stream()
                    .map(record -> assemble(record, TYPE_LOST,
                            counterpartMap.get(record.getFoundItemId()), anchor, dict))
                    .toList());
            fillGroupCounters(group);
            groups.add(group);
        }
        return groups;
    }

    private List<MatchAnchorGroupVO> buildFoundGroups(List<FoundItem> anchors, List<MatchRecord> records,
                                                      Map<Long, LostItem> counterpartMap, MatchDict dict) {
        Map<Long, List<MatchRecord>> byAnchor = records.stream()
                .collect(Collectors.groupingBy(MatchRecord::getFoundItemId));
        List<MatchAnchorGroupVO> groups = new ArrayList<>();
        for (FoundItem anchor : anchors) {
            List<MatchRecord> list = byAnchor.get(anchor.getId());
            if (list == null || list.isEmpty()) {
                continue;
            }
            MatchAnchorGroupVO group = new MatchAnchorGroupVO();
            group.setAnchor(summarizeFound(anchor, dict));
            group.setRecords(list.stream()
                    .map(record -> assemble(record, TYPE_FOUND,
                            anchor, counterpartMap.get(record.getLostItemId()), dict))
                    .toList());
            fillGroupCounters(group);
            groups.add(group);
        }
        return groups;
    }

    private void fillGroupCounters(MatchAnchorGroupVO group) {
        group.setRecordCount(group.getRecords().size());
        group.setTopScore(group.getRecords().stream()
                .map(MatchRecordVO::getTotalScore)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(null));
    }

    private MatchRecordVO assemble(MatchRecord record, String anchorType, FoundItem found, LostItem lost,
                                   MatchDict dict) {
        MatchRecordVO vo = new MatchRecordVO();
        vo.setId(record.getId());
        vo.setFoundItemId(record.getFoundItemId());
        vo.setLostItemId(record.getLostItemId());
        vo.setTotalScore(record.getTotalScore());
        vo.setDimensionScores(parseScoreMap(record.getDimensionScores()));
        boolean sensitivePair = (found != null && dict.sensitiveCategoryIds().contains(found.getCategoryId()))
                || (lost != null && dict.sensitiveCategoryIds().contains(lost.getCategoryId()));
        Map<String, String> reasons = parseReasonMap(record.getReasons());
        List<String> doubts = JsonUtils.parseList(record.getDoubts(), String.class);
        if (sensitivePair) {
            // 模型依据/疑点可能复述 OCR 姓名、完整卡号；两种报告入口均在展示侧保护。
            // 只返回已存在维度的受控提示，不改匹配 AI 使用的实体或数据库原始结果。
            Map<String, String> publicReasons = new LinkedHashMap<>();
            for (String dimension : List.of("category", "time", "location", "feature")) {
                if (reasons.containsKey(dimension)) {
                    publicReasons.put(dimension, SensitiveUtils.CREDENTIAL_PUBLIC_DESCRIPTION);
                }
            }
            vo.setReasons(publicReasons);
            vo.setDoubts(doubts.isEmpty() ? List.of() : List.of(SensitiveUtils.CREDENTIAL_PUBLIC_DESCRIPTION));
        } else {
            vo.setReasons(reasons);
            vo.setDoubts(doubts);
        }
        vo.setStatus(record.getStatus());
        vo.setStatusLabel(MatchStatus.label(record.getStatus() == null ? MatchStatus.PENDING : record.getStatus()));
        vo.setModel(record.getModel());
        vo.setDuration(record.getDuration());
        vo.setAnalyzeTime(record.getAnalyzeTime());
        vo.setErrorMsg(sensitivePair && record.getErrorMsg() != null
                ? SensitiveUtils.CREDENTIAL_PUBLIC_DESCRIPTION : record.getErrorMsg());
        vo.setCounterpart(TYPE_LOST.equals(anchorType) ? summarizeFound(found, dict) : summarizeLost(lost, dict));
        return vo;
    }

    private Map<String, Integer> parseScoreMap(String json) {
        Map<String, Integer> scores = new LinkedHashMap<>();
        JsonUtils.parseMap(json).forEach((key, value) -> {
            if (value instanceof Number number) {
                scores.put(key, number.intValue());
            }
        });
        return scores;
    }

    private Map<String, String> parseReasonMap(String json) {
        Map<String, String> reasons = new LinkedHashMap<>();
        JsonUtils.parseMap(json).forEach((key, value) -> {
            if (value != null) {
                reasons.put(key, String.valueOf(value));
            }
        });
        return reasons;
    }

    private MatchItemSummary summarizeFound(FoundItem item, MatchDict dict) {
        if (item == null) {
            return null;
        }
        MatchItemSummary summary = new MatchItemSummary();
        summary.setItemType(TYPE_FOUND);
        summary.setId(item.getId());
        Integer status = item.getStatus();
        boolean ended = status != null
                && (status == ItemStatus.FOUND_RETURNED || status == ItemStatus.FOUND_CLOSED);
        fillSummary(summary, item.getTitle(), item.getCategoryId(), item.getImages(), item.getLocationId(),
                item.getLocationDetail(), status, status == null ? null : ItemStatus.foundLabel(status),
                item.getPickupTime(), "拾获时间", ended, dict);
        return summary;
    }

    private MatchItemSummary summarizeLost(LostItem item, MatchDict dict) {
        if (item == null) {
            return null;
        }
        MatchItemSummary summary = new MatchItemSummary();
        summary.setItemType(TYPE_LOST);
        summary.setId(item.getId());
        Integer status = item.getStatus();
        boolean ended = status != null
                && (status == ItemStatus.LOST_FOUND || status == ItemStatus.LOST_CLOSED);
        fillSummary(summary, item.getTitle(), item.getCategoryId(), item.getImages(), item.getLocationId(),
                item.getLocationDetail(), status, status == null ? null : ItemStatus.lostLabel(status),
                item.getLostTime(), "丢失时间", ended, dict);
        return summary;
    }

    /** 摘要卡片组装：证件卡类标题与地点补充说明在展示侧脱敏（库中存原文） */
    private void fillSummary(MatchItemSummary summary, String title, Long categoryId, String images,
                             Long locationId, String locationDetail, Integer status, String statusLabel,
                             LocalDateTime itemTime, String timeLabel, boolean ended, MatchDict dict) {
        boolean sensitive = dict.sensitiveCategoryIds().contains(categoryId);
        summary.setTitle(sensitive ? SensitiveUtils.publicCredentialTitle(dict.categoryPaths().get(categoryId),
                TYPE_LOST.equals(summary.getItemType())) : title);
        List<String> imageList = SensitiveUtils.imagesForDisplay(JsonUtils.parseStringList(images), sensitive, false);
        summary.setCoverImage(imageList.isEmpty() ? null : imageList.get(0));
        summary.setImageCount(imageList.size());
        summary.setCategoryId(categoryId);
        summary.setCategoryName(dict.categoryPaths().get(categoryId));
        summary.setLocationName(locationId == null ? null : dict.locationPaths().get(locationId));
        summary.setLocationDetail(sensitive ? SensitiveUtils.maskText(locationDetail) : locationDetail);
        summary.setStatus(status);
        summary.setStatusLabel(statusLabel);
        summary.setItemTime(itemTime);
        summary.setTimeLabel(timeLabel);
        summary.setSensitive(sensitive);
        summary.setEnded(ended);
    }

    /** 分类/地点字典一次加载：全路径 + 证件卡类集合（子类继承大类标记，口径与大厅/详情一致） */
    private MatchDict loadMatchDict() {
        List<Category> categories = categoryService.list();
        Map<Long, Category> categoryById = categories.stream()
                .collect(Collectors.toMap(Category::getId, c -> c, (a, b) -> a));
        Map<Long, String> categoryPaths = new HashMap<>();
        Set<Long> sensitiveIds = categories.stream()
                .filter(c -> c.getSensitive() != null && c.getSensitive() == 1)
                .map(Category::getId).collect(Collectors.toSet());
        for (Category category : categories) {
            Category parent = category.getParentId() == null || category.getParentId() == 0
                    ? null : categoryById.get(category.getParentId());
            categoryPaths.put(category.getId(), parent == null
                    ? category.getName() : parent.getName() + "-" + category.getName());
            if (parent != null && sensitiveIds.contains(parent.getId())) {
                sensitiveIds.add(category.getId());
            }
        }

        List<Location> locations = locationService.list();
        Map<Long, Location> locationById = locations.stream()
                .collect(Collectors.toMap(Location::getId, l -> l, (a, b) -> a));
        Map<Long, String> locationPaths = new HashMap<>();
        for (Location location : locations) {
            Location parent = location.getParentId() == null || location.getParentId() == 0
                    ? null : locationById.get(location.getParentId());
            locationPaths.put(location.getId(), parent == null
                    ? location.getName() : parent.getName() + "/" + location.getName());
        }
        return new MatchDict(categoryPaths, sensitiveIds, locationPaths);
    }

    private record PairOutcome(MatchRecord record, boolean reused) {
    }

    private record MatchDict(Map<Long, String> categoryPaths, Set<Long> sensitiveCategoryIds,
                             Map<Long, String> locationPaths) {
    }
}
