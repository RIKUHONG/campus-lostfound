package com.lostfound.project.controller;

import com.lostfound.project.common.MatchStatus;
import com.lostfound.project.common.MinuteRateLimiter;
import com.lostfound.project.common.Result;
import com.lostfound.project.config.AsyncConfig;
import com.lostfound.project.dto.MatchAnalyzeResult;
import com.lostfound.project.dto.MatchRecordsVO;
import com.lostfound.project.entity.MatchRecord;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.security.SecurityUtils;
import com.lostfound.project.service.MatchProgressListener;
import com.lostfound.project.service.MatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * AI 智能匹配接口（链路 B 对外暴露）
 * analyze-stream 按阶段协议推送：phase(retrieve 候选数) → phase(compare 逐对进度) →
 * result(逐条匹配记录 + 对方信息摘要卡片) → phase(done) + [DONE]；异常 event:error；
 * 库中已有完整记录时同样走 SSE 但秒回（复用记录，阶段快速通过），禁止一个 loading 到底后一次性出结果
 */
@Slf4j
@Tag(name = "AI 智能匹配", description = "详情页 SSE 匹配分析 / 我的匹配列表")
@RestController
@RequestMapping("/match")
public class MatchController {

    private static final String TYPE_FOUND = "found";
    private static final String TYPE_LOST = "lost";
    /** SSE 超时：单次分析 ≤8 对 × 模型耗时，留足余量 */
    private static final long SSE_TIMEOUT_MS = 120_000L;

    private final MatchService matchService;
    private final MinuteRateLimiter rateLimiter;
    private final ThreadPoolTaskExecutor matchExecutor;

    @Value("${project.ai.rate-limit.match-per-minute:10}")
    private int matchPerMinute;

    public MatchController(MatchService matchService, MinuteRateLimiter rateLimiter,
                           @Qualifier(AsyncConfig.MATCH_EXECUTOR) ThreadPoolTaskExecutor matchExecutor) {
        this.matchService = matchService;
        this.rateLimiter = rateLimiter;
        this.matchExecutor = matchExecutor;
    }

    @Operation(summary = "AI 匹配分析（SSE 分阶段）", description = "foundItemId / lostItemId 二选一；"
            + "事件流 phase(retrieve→compare 进度) + result(逐条记录含对方摘要卡片) + phase(done) + [DONE]，异常 event:error；"
            + "同用户每分钟最多分析 10 次")
    @GetMapping(value = "/analyze-stream")
    public SseEmitter analyzeStream(@RequestParam(required = false) Long foundItemId,
                                    @RequestParam(required = false) Long lostItemId) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        String anchorType = foundItemId != null ? TYPE_FOUND : TYPE_LOST;
        StreamListener listener = new StreamListener(emitter, anchorType);

        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            listener.fail("401", "请先登录后再发起匹配分析");
            return emitter;
        }
        if ((foundItemId == null) == (lostItemId == null)) {
            listener.fail("400", "foundItemId 与 lostItemId 必须二选一");
            return emitter;
        }
        if (!rateLimiter.allow("match:" + userId, matchPerMinute)) {
            listener.fail("429", "匹配分析请求过于频繁（每分钟最多 " + matchPerMinute + " 次），请稍后再试");
            return emitter;
        }

        Long anchorId = foundItemId != null ? foundItemId : lostItemId;
        log.info("[Match] SSE 匹配分析启动：user={}，{}#{}", userId, anchorType, anchorId);
        // 分析在 matchExecutor 上执行，事件随阶段逐条推送；连接中断只停止推送，已完成的落库结果不受影响
        matchExecutor.execute(() -> {
            try {
                MatchAnalyzeResult result = foundItemId != null
                        ? matchService.analyzeFound(foundItemId, listener)
                        : matchService.analyzeLost(lostItemId, listener);
                listener.finish(result);
            } catch (Exception e) {
                log.error("[Match] SSE 匹配分析异常：{}#{}", anchorType, anchorId, e);
                listener.fail("500", e instanceof CustomException custom
                        ? custom.getMessage() : "匹配分析失败，请稍后重试");
            }
        });
        return emitter;
    }

    @Operation(summary = "我的匹配列表", description = "纯读库不重新分析：按我发布的寻物/我发布的招领分组，"
            + "记录含四维得分、依据、疑点与对方信息摘要卡片，并返回当前推送阈值")
    @GetMapping("/records")
    public Result<MatchRecordsVO> records() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
        return Result.success(matchService.myRecords(userId));
    }

    /**
     * SSE 过程回调：MatchProgressListener 事件 → SSE 协议事件；
     * 客户端断开后仅停止推送，分析本身继续完成并落库（结果可在"我的匹配"中查看）
     */
    private class StreamListener implements MatchProgressListener {

        private final SseEmitter emitter;
        private final String anchorType;
        private final AtomicBoolean broken = new AtomicBoolean(false);

        StreamListener(SseEmitter emitter, String anchorType) {
            this.emitter = emitter;
            this.anchorType = anchorType;
            emitter.onCompletion(() -> broken.set(true));
            emitter.onTimeout(() -> {
                broken.set(true);
                log.warn("[Match] SSE 连接超时：{} 侧推送已停止", anchorType);
                emitter.complete();
            });
        }

        @Override
        public void onStage(String stage, String message) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("stage", stage);
            data.put("message", message);
            send("phase", data);
        }

        @Override
        public void onRetrieved(int candidateCount) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("stage", STAGE_RETRIEVE);
            data.put("count", candidateCount);
            data.put("message", candidateCount > 0
                    ? "已检索到 " + candidateCount + " 条候选" : "暂无候选信息");
            send("phase", data);
        }

        @Override
        public void onCompareProgress(int current, int total) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("stage", STAGE_COMPARE);
            data.put("message", "AI 比对物品特征");
            data.put("current", current);
            data.put("total", total);
            send("phase", data);
        }

        @Override
        public void onRecord(MatchRecord record) {
            send("result", matchService.buildRecordView(record, anchorType));
        }

        void finish(MatchAnalyzeResult result) {
            // 新打分的候选全部失败（如模型 Key 配错）时以 error 事件收尾，前端可见明确错误并可重试；
            // 失败记录已随 result 事件逐条推送（status 停留待分析 + error_msg 留痕）
            if (allNewScoresFailed(result)) {
                String message = result.getRecords().stream()
                        .map(record -> matchService.buildRecordView(record, anchorType).getErrorMsg())
                        .filter(Objects::nonNull)
                        .findFirst()
                        .orElse("AI 打分失败，请稍后重试");
                fail("500", message);
                return;
            }
            try {
                if (!broken.get()) {
                    emitter.send(SseEmitter.event().data("[DONE]"));
                }
            } catch (IOException | IllegalStateException e) {
                log.debug("[Match] SSE 结束标记发送失败（连接已断开）：{}", e.getMessage());
            } finally {
                broken.set(true);
                emitter.complete();
            }
        }

        private boolean allNewScoresFailed(MatchAnalyzeResult result) {
            return result != null && result.getScoredCount() > 0
                    && result.getRecords().stream().noneMatch(record -> record.getStatus() != null
                    && record.getStatus() == MatchStatus.COMPLETED);
        }

        void fail(String code, String message) {
            try {
                if (!broken.get()) {
                    Map<String, Object> data = new LinkedHashMap<>();
                    data.put("code", code);
                    data.put("message", message);
                    emitter.send(SseEmitter.event().name("error").data(data));
                }
            } catch (IOException | IllegalStateException e) {
                log.debug("[Match] SSE 错误事件发送失败（连接已断开）：{}", e.getMessage());
            } finally {
                broken.set(true);
                emitter.complete();
            }
        }

        private void send(String event, Object data) {
            if (broken.get()) {
                return;
            }
            try {
                emitter.send(SseEmitter.event().name(event).data(data));
            } catch (IOException | IllegalStateException e) {
                broken.set(true);
                log.debug("[Match] SSE 推送中断：{}", e.getMessage());
            }
        }
    }
}
