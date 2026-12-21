package com.lostfound.project.service;

import com.lostfound.project.dto.AssistantMessageVO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * 寻物助手对话服务（链路 C 编排）
 * 检索增强 + 多轮上下文 + SSE 事件流：stage(retrieval 含命中数) → card(found/lost/guide 逐条) →
 * content(文本片段流式) → followup(【追问】行剥离单独推送) → done / error；
 * 完整回复与用户消息落库（卡片以 LF_CARDS 注释块追加），会话标题自动生成
 */
public interface AssistantChatService {

    /**
     * 流式对话：GET /assistant/chat-stream 的实现，返回 SSE 事件流
     *
     * @param sessionId   会话ID（不存在时自动创建；归属他人时拒绝）
     * @param message     用户消息
     * @param userId      当前登录用户
     * @param regenerate  重新生成：丢弃该会话最后一条 assistant 回答且不重复保存用户消息
     */
    SseEmitter chatStream(String sessionId, String message, Long userId, boolean regenerate);

    /**
     * 历史消息：assistant content 中的 LF_CARDS 注释块剥离为 cards 字段（历史回放显示卡片）
     */
    List<AssistantMessageVO> historyMessages(String sessionId);
}
