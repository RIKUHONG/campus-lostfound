package com.lostfound.project.service.impl;

import com.lostfound.project.common.MinuteRateLimiter;
import com.lostfound.project.dto.AiDescribeResponse;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.service.AiWritingService;
import com.lostfound.project.utils.SensitiveWords;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Set;

/**
 * AI 帮写实现：调对话模型（spring.ai.openai 配置的 ChatClient）扩写要点
 * 失败明确报错由用户手动填写，禁止吞错返回空成功；要点与生成结果双向过敏感词
 */
@Slf4j
@Service
public class AiWritingServiceImpl implements AiWritingService {

    private static final String SYSTEM_PROMPT = "你是校园失物招领平台的发布文案助手。"
            + "把用户提供的一句话要点扩写成一段规范的物品描述：涵盖物品外观特征（颜色、品牌、型号、数量）、"
            + "时间与地点线索、可辨识的独有细节；拾获招领侧重拾获经过与物品现状，寻物启事侧重丢失经过并礼貌表达寻回意愿。"
            + "只依据要点扩写，不编造要点之外的事实，不添加联系方式，纯文本 60-120 字，"
            + "不使用标题、列表、表情或任何 markdown 格式，只输出描述正文。";

    private static final String TYPE_FOUND = "found";
    private static final String TYPE_LOST = "lost";
    private static final Set<String> TYPES = Set.of(TYPE_FOUND, TYPE_LOST);

    private final ChatClient chatClient;
    private final MinuteRateLimiter rateLimiter;

    @Value("${project.ai.rate-limit.chat-per-minute:30}")
    private int chatPerMinute;

    public AiWritingServiceImpl(ChatClient chatClient, MinuteRateLimiter rateLimiter) {
        this.chatClient = chatClient;
        this.rateLimiter = rateLimiter;
    }

    @Override
    public AiDescribeResponse describe(String type, String brief, Long userId) {
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
        if (!rateLimiter.allow("chat:" + userId, chatPerMinute)) {
            throw new CustomException("429", "AI 帮写请求过于频繁（每分钟最多 " + chatPerMinute + " 次），请稍后再试或手动填写");
        }
        String publishType = normalizeType(type);
        String briefText = brief.trim();

        String hitWord = SensitiveWords.findFirst(briefText);
        if (hitWord != null) {
            throw new CustomException("要点包含违禁词「" + hitWord + "」，请修改后重试");
        }

        long start = System.currentTimeMillis();
        try {
            String content = chatClient.prompt()
                    .system(SYSTEM_PROMPT)
                    .user("发布类型：" + (TYPE_LOST.equals(publishType) ? "寻物启事" : "拾获招领")
                            + "。物品与经过要点：" + briefText)
                    .call()
                    .content();
            String description = content == null ? "" : content.trim();
            if (!StringUtils.hasText(description)) {
                throw new CustomException("AI 帮写未生成有效内容，请手动填写描述");
            }
            String generatedHit = SensitiveWords.findFirst(description);
            if (generatedHit != null) {
                log.warn("AI 帮写生成内容命中违禁词「{}」，已拦截：user={}", generatedHit, userId);
                throw new CustomException("AI 生成内容包含违禁词，请手动填写描述");
            }
            log.info("AI 帮写完成：user={}，type={}，耗时 {}ms，长度 {} 字",
                    userId, publishType, System.currentTimeMillis() - start, description.length());
            return AiDescribeResponse.builder().description(description).build();
        } catch (CustomException e) {
            throw e;
        } catch (Exception e) {
            log.error("AI 帮写调用失败：user={}，{}", userId, e.getMessage());
            throw new CustomException("AI 帮写服务暂不可用，请手动填写描述");
        }
    }

    private String normalizeType(String type) {
        if (!StringUtils.hasText(type) || TYPE_FOUND.equals(type.trim())) {
            return TYPE_FOUND;
        }
        String value = type.trim();
        if (!TYPES.contains(value)) {
            throw new CustomException("发布类型无效，仅支持 found / lost");
        }
        return value;
    }
}
