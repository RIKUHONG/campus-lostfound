package com.lostfound.project.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.lostfound.project.dto.MatchScoreResult;
import com.lostfound.project.dto.VisionResult;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.LostItem;
import com.lostfound.project.service.CategoryService;
import com.lostfound.project.service.LocationService;
import com.lostfound.project.service.MatchAiService;
import com.lostfound.project.utils.JsonUtils;
import com.lostfound.project.utils.SensitiveUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * AI 逐维打分实现（链路 B 第二步）
 * 走对话模型（spring.ai.openai 的 ChatClient），单次调用以 0.3 低温覆盖默认采样参数保证打分稳定；
 * 每对一个独立请求，依据必须引用双方真实字段，分数随物品对变化；证件卡类信息注入前统一脱敏
 */
@Slf4j
@Service
public class MatchAiServiceImpl implements MatchAiService {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 描述摘要注入上限（长描述截断，避免 prompt 膨胀） */
    private static final int DESCRIPTION_LIMIT = 400;

    private static final double TEMPERATURE = 0.3;

    private static final String SYSTEM_PROMPT = "你是校园失物招领平台的智能匹配评估专家，判断一条拾获招领信息与一条寻物启事"
            + "是否指向同一件物品并逐维打分。严格规则：\n"
            + "1. 只输出一个 JSON 对象，禁止输出任何解释、前后缀文字或 markdown 代码块。\n"
            + "2. JSON 结构固定：{\"totalScore\":整数,\"scores\":{\"category\":整数,\"time\":整数,"
            + "\"location\":整数,\"feature\":整数},\"reasons\":{\"category\":\"一句依据\",\"time\":\"一句依据\","
            + "\"location\":\"一句依据\",\"feature\":\"一句依据\"},\"doubts\":[\"疑点描述\"]}。\n"
            + "3. 分数均为 0-100 整数：category=分类一致性；time=时间吻合度（拾获时间是否落在丢失时间附近合理窗口）；"
            + "location=地点吻合度（是否同建筑或邻近区域）；feature=特征吻合度（颜色、品牌、型号、独有辨识特征比对，"
            + "权重最高，特征相互矛盾时必须低分并在疑点中说明）。totalScore 为综合结论，特征吻合度低于 40 时"
            + "totalScore 不得高于 60。\n"
            + "4. reasons 每一句必须直接引用双方信息中的真实字段内容（如具体颜色、品牌、型号、挂饰、磨损、时间差、"
            + "地点名），不同物品对的依据必须不同，禁止出现与双方字段无关的空泛套话。\n"
            + "5. doubts 列出双方矛盾或无法核验之处（如颜色不一致、型号对不上、时间对不上）；无疑点输出空数组。\n"
            + "6. 某维度信息缺失时保守给 50 分左右并在依据中注明「对方未提供」，不得臆造不存在的字段。";

    private final ChatClient chatClient;
    private final CategoryService categoryService;
    private final LocationService locationService;

    @Value("${spring.ai.openai.chat.options.model:deepseek-ai/DeepSeek-V4.1-Flash}")
    private String modelName;

    public MatchAiServiceImpl(ChatClient chatClient, CategoryService categoryService,
                              LocationService locationService) {
        this.chatClient = chatClient;
        this.categoryService = categoryService;
        this.locationService = locationService;
    }

    @Override
    public MatchScoreResult score(FoundItem found, LostItem lost) {
        long start = System.currentTimeMillis();
        String userPrompt = buildUserPrompt(found, lost);

        MatchScoreResult result;
        String lastError = null;
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                String content = chatClient.prompt()
                        .options(OpenAiChatOptions.builder().temperature(TEMPERATURE).build())
                        .system(SYSTEM_PROMPT)
                        .user(userPrompt)
                        .call()
                        .content();
                result = parse(content);
                if (result.isSuccess()) {
                    result.setDurationMs((int) (System.currentTimeMillis() - start));
                    log.info("[Match] AI 打分成功：foundId={}，lostId={}，totalScore={}，耗时 {}ms",
                            found.getId(), lost.getId(), result.getTotalScore(), result.getDurationMs());
                    return result;
                }
                lastError = result.getErrorMsg();
                log.warn("[Match] AI 打分输出解析失败（第 {} 次）：foundId={}，lostId={}，原因：{}",
                        attempt, found.getId(), lost.getId(), lastError);
            } catch (Exception e) {
                lastError = mapError(e);
                log.warn("[Match] AI 打分调用异常（第 {} 次）：foundId={}，lostId={}，原因：{}",
                        attempt, found.getId(), lost.getId(), lastError);
            }
        }
        int durationMs = (int) (System.currentTimeMillis() - start);
        log.error("[Match] AI 打分最终失败：foundId={}，lostId={}，耗时 {}ms，原因：{}",
                found.getId(), lost.getId(), durationMs, lastError);
        return MatchScoreResult.failed(modelName, durationMs,
                lastError == null ? "模型多次调用未返回有效结果" : lastError);
    }

    /**
     * 解析容错同链路 A：围栏剥离 → 花括号平衡块 → Jackson 容错构建（MatchScoreResult 内逐字段降级）
     */
    private MatchScoreResult parse(String rawOutput) {
        String json = JsonUtils.extractJsonBlock(rawOutput);
        JsonNode node = json != null ? JsonUtils.parseTree(json) : null;
        return MatchScoreResult.of(node, modelName, 0);
    }

    /**
     * 双方完整结构化档案注入；证件卡类卡号/姓名等敏感串先脱敏再进入 prompt，
     * 防止模型在依据中回显原文敏感信息
     */
    private String buildUserPrompt(FoundItem found, LostItem lost) {
        return "【招领信息（拾获方登记）】\n" + buildProfile("招领", found.getTitle(), found.getCategoryId(),
                found.getPickupTime(), "拾获时间", found.getLocationId(), found.getLocationDetail(),
                found.getAiFeatures(), found.getDescription())
                + "\n\n【寻物启事（失主登记）】\n" + buildProfile("寻物", lost.getTitle(), lost.getCategoryId(),
                lost.getLostTime(), "丢失时间", lost.getLocationId(), lost.getLocationDetail(),
                lost.getAiFeatures(), lost.getDescription())
                + "\n\n请逐维对比以上两条信息，判断是否为同一件物品，只输出规定结构的 JSON。";
    }

    private String buildProfile(String roleLabel, String title, Long categoryId, LocalDateTime time, String timeLabel,
                                Long locationId, String locationDetail, String aiFeatures, String description) {
        StringBuilder profile = new StringBuilder();
        profile.append("信息类型：").append(roleLabel).append('\n');
        profile.append("标题：").append(mask(title)).append('\n');
        profile.append("分类：").append(categoryId == null ? "未分类" : safePath(categoryService.buildFullPath(categoryId)))
                .append('\n');
        profile.append(timeLabel).append("：").append(time == null ? "未填写" : time.format(TIME_FORMATTER)).append('\n');
        String locationPath = locationId == null ? null : safePath(locationService.buildFullPath(locationId));
        if (locationPath != null) {
            profile.append("地点：").append(locationPath);
            if (hasText(locationDetail)) {
                profile.append("（").append(mask(locationDetail)).append("）");
            }
            profile.append('\n');
        } else {
            profile.append("地点：未填写");
            if (hasText(locationDetail)) {
                profile.append("（补充：").append(mask(locationDetail)).append("）");
            }
            profile.append('\n');
        }
        profile.append("AI 识别特征：").append(buildFeatureLine(aiFeatures)).append('\n');
        profile.append("描述摘要：").append(summarize(description));
        return profile.toString();
    }

    private String buildFeatureLine(String aiFeatures) {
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
        if (hasText(value)) {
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
        line.append(label).append(' ');
        line.append(String.join("、", chips.stream().filter(this::hasText).map(this::mask).toList()));
    }

    private String summarize(String description) {
        if (!hasText(description)) {
            return "未填写";
        }
        String text = mask(description.trim());
        return text.length() > DESCRIPTION_LIMIT ? text.substring(0, DESCRIPTION_LIMIT) + "…（后略）" : text;
    }

    private String mask(String text) {
        return text == null ? null : SensitiveUtils.maskText(text);
    }

    private boolean hasText(String text) {
        return text != null && !text.isBlank();
    }

    private String safePath(String path) {
        return hasText(path) ? path : "未知";
    }

    /**
     * 调用异常转可读文案（认证失败 / 余额不足 / 限流 / 超时），兜底截断原始信息
     */
    private String mapError(Exception e) {
        String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        String lower = message.toLowerCase();
        if (lower.contains("401") || lower.contains("unauthorized") || lower.contains("invalid token")
                || lower.contains("api key")) {
            return "匹配服务认证失败：API Key 无效或无权限";
        }
        if (lower.contains("insufficient") || lower.contains("balance") || lower.contains("quota")
                || message.contains("余额")) {
            return "匹配服务余额不足，模型账户需要充值";
        }
        if (lower.contains("429") || lower.contains("rate limit")) {
            return "匹配服务请求过于频繁（服务商限流），请稍后重试";
        }
        if (lower.contains("timeout") || lower.contains("timed out")) {
            return "匹配服务响应超时，请稍后重试";
        }
        return message.length() > 200 ? message.substring(0, 200) + "…" : message;
    }
}
