package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.lostfound.project.common.MinuteRateLimiter;
import com.lostfound.project.dto.ClaimAiAdvice;
import com.lostfound.project.dto.VisionResult;
import com.lostfound.project.entity.Claim;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.LostItem;
import com.lostfound.project.mapper.ClaimMapper;
import com.lostfound.project.service.CategoryService;
import com.lostfound.project.service.ClaimAiService;
import com.lostfound.project.service.LocationService;
import com.lostfound.project.utils.JsonUtils;
import com.lostfound.project.utils.SensitiveUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 认领 AI 辅助比对建议实现
 * 走对话模型（低温 0.3），依据必须引用登记特征与申请人描述的真实字段；
 * 解析容错同链路 A（围栏剥离 → 花括号平衡块 → Jackson 字段降级），失败重试 1 次；
 * 任何失败只返回"AI 比对暂不可用"不抛错，人工审核不受阻塞；成功结果落 claim.ai_advice 供复用
 */
@Slf4j
@Service
public class ClaimAiServiceImpl implements ClaimAiService {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 描述摘要注入上限 */
    private static final int DESCRIPTION_LIMIT = 400;

    private static final double TEMPERATURE = 0.3;

    private static final String SYSTEM_PROMPT = "你是校园失物招领平台的认领审核辅助专家，帮助审核人判断一条认领申请"
            + "是否来自真实失主。审核人将提供物品登记信息（拾获方登记 + AI 识别特征）与申请人的独有特征描述。"
            + "严格规则：\n"
            + "1. 只输出一个 JSON 对象，禁止输出任何解释、前后缀文字或 markdown 代码块。\n"
            + "2. JSON 结构固定：{\"advice\":\"倾向通过|倾向拒绝|需人工核验\",\"confidence\":整数,\"reason\":\"一句依据\"}。\n"
            + "3. 判断标准：申请人描述命中登记信息中不易被外人知晓的独有细节（挂饰、磨损、贴纸、刻字、夹层物品、"
            + "数量与配件等）→ 倾向通过；描述与登记特征明显矛盾（颜色、品牌、型号、数量对不上）→ 倾向拒绝；"
            + "仅泛泛描述无独有细节、部分吻合存疑、或需当面核对实物 → 需人工核验。\n"
            + "4. 证件卡类物品（校园卡/身份证/银行卡等）的卡面信息线上无法核实，advice 必须为 需人工核验。\n"
            + "5. reason 必须直接引用双方内容中的真实词句（如申请人原词与登记特征词），禁止空泛套话与编造。\n"
            + "6. confidence 为对该建议的把握度（0-100 整数），证据不足时给低分。";

    private final ChatClient chatClient;
    private final MinuteRateLimiter rateLimiter;
    private final ClaimMapper claimMapper;
    private final CategoryService categoryService;
    private final LocationService locationService;

    @Value("${spring.ai.openai.chat.options.model:deepseek-ai/DeepSeek-V4.1-Flash}")
    private String modelName;

    @Value("${project.ai.rate-limit.chat-per-minute:30}")
    private int chatPerMinute;

    public ClaimAiServiceImpl(ChatClient chatClient, MinuteRateLimiter rateLimiter, ClaimMapper claimMapper,
                              CategoryService categoryService, LocationService locationService) {
        this.chatClient = chatClient;
        this.rateLimiter = rateLimiter;
        this.claimMapper = claimMapper;
        this.categoryService = categoryService;
        this.locationService = locationService;
    }

    @Override
    public ClaimAiAdvice advise(Claim claim, FoundItem found, LostItem lost, Long auditorId) {
        // 计入 chat 限流：超限同样按"暂不可用"降级，不阻塞人工审核
        if (!rateLimiter.allow("chat:" + auditorId, chatPerMinute)) {
            return ClaimAiAdvice.unavailable("AI 比对请求过于频繁（每分钟最多 " + chatPerMinute + " 次），请稍后重试或直接人工判断");
        }
        // 已生成过的建议直接复用，不再消耗模型调用（口径同匹配记录复用）
        ClaimAiAdvice stored = ClaimAiAdvice.of(JsonUtils.parseTree(claim.getAiAdvice()));
        if (stored != null && Boolean.TRUE.equals(stored.getAvailable())) {
            return stored;
        }

        long start = System.currentTimeMillis();
        String userPrompt = buildUserPrompt(claim, found, lost);
        String lastError = null;
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                String content = chatClient.prompt()
                        .options(OpenAiChatOptions.builder().temperature(TEMPERATURE).build())
                        .system(SYSTEM_PROMPT)
                        .user(userPrompt)
                        .call()
                        .content();
                ClaimAiAdvice advice = parse(content);
                if (advice != null) {
                    log.info("[Claim] AI 比对建议生成成功：claimId={}，advice={}，confidence={}，耗时 {}ms",
                            claim.getId(), advice.getAdvice(), advice.getConfidence(),
                            System.currentTimeMillis() - start);
                    return store(claim, advice);
                }
                lastError = "模型输出解析失败";
                log.warn("[Claim] AI 比对建议输出解析失败（第 {} 次）：claimId={}", attempt, claim.getId());
            } catch (Exception e) {
                lastError = mapError(e);
                log.warn("[Claim] AI 比对建议调用异常（第 {} 次）：claimId={}，原因：{}",
                        attempt, claim.getId(), lastError);
            }
        }
        log.error("[Claim] AI 比对建议最终失败：claimId={}，耗时 {}ms，原因：{}",
                claim.getId(), System.currentTimeMillis() - start, lastError);
        return ClaimAiAdvice.unavailable("AI 比对暂不可用，请人工判断");
    }

    /** 解析容错同链路 A：围栏剥离 → 花括号平衡块 → Jackson 容错构建 */
    private ClaimAiAdvice parse(String rawOutput) {
        String json = JsonUtils.extractJsonBlock(rawOutput);
        JsonNode node = json != null ? JsonUtils.parseTree(json) : null;
        if (node == null) {
            return null;
        }
        ClaimAiAdvice advice = new ClaimAiAdvice();
        advice.setAdvice(ClaimAiAdvice.normalize(node.path("advice").asText(null)));
        advice.setConfidence(node.path("confidence").asInt(-1) < 0
                ? null : Math.min(node.path("confidence").asInt(), 100));
        advice.setReason(trimReason(node.path("reason").asText(null)));
        // 建议值与依据均缺失视为解析失败，禁止伪造
        return advice.getAdvice() == null && advice.getReason() == null ? null : advice;
    }

    private ClaimAiAdvice store(Claim claim, ClaimAiAdvice advice) {
        ClaimAiAdvice stored = advice.forStore();
        stored.setAvailable(true);
        claim.setAiAdvice(JsonUtils.toJson(stored));
        claimMapper.update(null, Wrappers.<Claim>lambdaUpdate()
                .eq(Claim::getId, claim.getId())
                .set(Claim::getAiAdvice, claim.getAiAdvice()));
        return stored;
    }

    /**
     * 双方证据注入；证件卡类卡号/姓名等敏感串先脱敏再进入 prompt，
     * 防止模型在依据中回显原文敏感信息（口径同匹配引擎）
     */
    private String buildUserPrompt(Claim claim, FoundItem found, LostItem lost) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("【物品登记信息（拾获方登记）】\n");
        prompt.append("标题：").append(mask(found.getTitle())).append('\n');
        prompt.append("分类：").append(categoryId(found.getCategoryId())).append('\n');
        prompt.append("拾获时间：").append(found.getPickupTime() == null
                ? "未填写" : found.getPickupTime().format(TIME_FORMATTER)).append('\n');
        prompt.append("拾获地点：").append(foundPath(found)).append('\n');
        prompt.append("AI 识别特征：").append(featureLine(found.getAiFeatures())).append('\n');
        prompt.append("登记描述摘要：").append(summarize(found.getDescription()));

        prompt.append("\n\n【申请人独有特征描述】\n").append(mask(claim.getFeatureDesc()));
        if (lost != null) {
            prompt.append("\n\n【申请人关联的寻物启事（辅助参考）】\n");
            prompt.append("标题：").append(mask(lost.getTitle())).append('\n');
            prompt.append("分类：").append(categoryId(lost.getCategoryId())).append('\n');
            prompt.append("丢失时间：").append(lost.getLostTime() == null
                    ? "未填写" : lost.getLostTime().format(TIME_FORMATTER)).append('\n');
            prompt.append("寻物描述摘要：").append(summarize(lost.getDescription()));
        }
        prompt.append("\n\n请对比申请人的描述与物品登记信息，判断其是否为真实失主，只输出规定结构的 JSON。");
        return prompt.toString();
    }

    private String featureLine(String aiFeatures) {
        VisionResult vision = JsonUtils.parse(aiFeatures, VisionResult.class);
        if (vision == null || !vision.hasAnyContent()) {
            return "无 AI 识别记录（手动登记）";
        }
        StringBuilder line = new StringBuilder();
        appendField(line, "颜色", vision.getColor());
        appendField(line, "品牌", vision.getBrand());
        appendField(line, "型号", vision.getModel());
        appendChips(line, "外观特征", vision.getStyleFeatures());
        appendChips(line, "独有特征", vision.getDistinctFeatures());
        appendField(line, "价值区间", vision.getValueRange());
        appendField(line, "识别摘要", vision.getSummary());
        return line.isEmpty() ? "无 AI 识别记录（手动登记）" : line.toString();
    }

    private void appendField(StringBuilder line, String label, String value) {
        if (StringUtils.hasText(value)) {
            if (line.length() > 0) {
                line.append("；");
            }
            line.append(label).append(' ').append(mask(value));
        }
    }

    private void appendChips(StringBuilder line, String label, List<String> chips) {
        if (chips == null || chips.isEmpty()) {
            return;
        }
        if (line.length() > 0) {
            line.append("；");
        }
        line.append(label).append(' ')
                .append(String.join("、", chips.stream().filter(StringUtils::hasText).map(this::mask).toList()));
    }

    private String summarize(String description) {
        if (!StringUtils.hasText(description)) {
            return "未填写";
        }
        String text = mask(description.trim());
        return text.length() > DESCRIPTION_LIMIT ? text.substring(0, DESCRIPTION_LIMIT) + "…（后略）" : text;
    }

    private String categoryId(Long categoryId) {
        if (categoryId == null) {
            return "未分类";
        }
        String path = categoryService.buildFullPath(categoryId);
        return StringUtils.hasText(path) ? path : "未分类";
    }

    private String foundPath(FoundItem found) {
        String path = found.getLocationId() == null ? null : locationService.buildFullPath(found.getLocationId());
        if (StringUtils.hasText(path)) {
            return StringUtils.hasText(found.getLocationDetail())
                    ? path + "（" + mask(found.getLocationDetail()) + "）" : path;
        }
        return "未填写";
    }

    private String trimReason(String reason) {
        if (!StringUtils.hasText(reason)) {
            return null;
        }
        String text = reason.trim();
        return text.length() > 200 ? text.substring(0, 200) + "…" : text;
    }

    private String mask(String text) {
        return text == null ? null : SensitiveUtils.maskText(text);
    }

    /** 调用异常转可读文案（认证失败 / 余额不足 / 限流 / 超时），兜底截断原始信息 */
    private String mapError(Exception e) {
        String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        String lower = message.toLowerCase();
        if (lower.contains("401") || lower.contains("unauthorized") || lower.contains("invalid token")
                || lower.contains("api key")) {
            return "比对服务认证失败：API Key 无效或无权限";
        }
        if (lower.contains("insufficient") || lower.contains("balance") || lower.contains("quota")
                || message.contains("余额")) {
            return "比对服务余额不足，模型账户需要充值";
        }
        if (lower.contains("429") || lower.contains("rate limit")) {
            return "比对服务请求过于频繁（服务商限流）";
        }
        if (lower.contains("timeout") || lower.contains("timed out")) {
            return "比对服务响应超时";
        }
        return message.length() > 200 ? message.substring(0, 200) + "…" : message;
    }
}
