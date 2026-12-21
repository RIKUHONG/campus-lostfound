package com.lostfound.project.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.lostfound.project.entity.AiChatMessage;
import com.lostfound.project.entity.AiChatSession;

import java.util.List;

public interface AiChatService extends IService<AiChatSession> {
    
    AiChatSession createSession(Long userId, String sessionId, String model);
    
    List<AiChatSession> getUserSessions(Long userId);
    
    boolean updateSessionTitle(String sessionId, String title);
    
    boolean deleteSession(String sessionId);
    
    boolean saveMessage(String sessionId, String role, String content);

    List<AiChatMessage> getSessionMessages(String sessionId);

    /** 删除会话最后一条 assistant 消息（重新生成场景），非 assistant 结尾时不删除 */
    boolean removeLastAssistantMessage(String sessionId);
}

