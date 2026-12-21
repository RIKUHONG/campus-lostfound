package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.lostfound.project.entity.AiChatMessage;
import com.lostfound.project.entity.AiChatSession;
import com.lostfound.project.mapper.AiChatMessageMapper;
import com.lostfound.project.mapper.AiChatSessionMapper;
import com.lostfound.project.service.AiChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AiChatServiceImpl extends ServiceImpl<AiChatSessionMapper, AiChatSession> implements AiChatService {
    
    private final AiChatMessageMapper messageMapper;
    
    @Override
    @Transactional
    public AiChatSession createSession(Long userId, String sessionId, String model) {
        AiChatSession session = new AiChatSession();
        // session_id 非空唯一键：调用方未指定时由服务端生成，避免直接触发 SQL 非空约束
        if (sessionId == null || sessionId.isBlank()) {
            sessionId = java.util.UUID.randomUUID().toString().replace("-", "");
        }
        session.setSessionId(sessionId);
        session.setUserId(userId);
        session.setTitle("新对话");
        session.setModel(model);
        session.setMessageCount(0);
        this.save(session);
        return session;
    }
    
    @Override
    public List<AiChatSession> getUserSessions(Long userId) {
        return this.lambdaQuery()
                .eq(AiChatSession::getUserId, userId)
                .orderByDesc(AiChatSession::getUpdateTime)
                .list();
    }
    
    @Override
    @Transactional
    public boolean updateSessionTitle(String sessionId, String title) {
        return this.update(new LambdaUpdateWrapper<AiChatSession>()
                .eq(AiChatSession::getSessionId, sessionId)
                .set(AiChatSession::getTitle, title));
    }
    
    @Override
    @Transactional
    public boolean deleteSession(String sessionId) {
        messageMapper.delete(new LambdaQueryWrapper<AiChatMessage>()
                .eq(AiChatMessage::getSessionId, sessionId));
        
        return this.remove(new LambdaQueryWrapper<AiChatSession>()
                .eq(AiChatSession::getSessionId, sessionId));
    }
    
    @Override
    @Transactional
    public boolean saveMessage(String sessionId, String role, String content) {
        AiChatMessage message = new AiChatMessage();
        message.setSessionId(sessionId);
        message.setRole(role);
        message.setContent(content);
        message.setTokens(content.length());
        
        int result = messageMapper.insert(message);
        
        if (result > 0) {
            this.lambdaUpdate()
                    .eq(AiChatSession::getSessionId, sessionId)
                    .setSql("message_count = message_count + 1")
                    .update();
        }
        
        return result > 0;
    }
    
    @Override
    public List<AiChatMessage> getSessionMessages(String sessionId) {
        return messageMapper.selectList(new LambdaQueryWrapper<AiChatMessage>()
                .eq(AiChatMessage::getSessionId, sessionId)
                .orderByAsc(AiChatMessage::getCreateTime)
                .orderByAsc(AiChatMessage::getId));
    }

    @Override
    @Transactional
    public boolean removeLastAssistantMessage(String sessionId) {
        AiChatMessage last = messageMapper.selectOne(new LambdaQueryWrapper<AiChatMessage>()
                .eq(AiChatMessage::getSessionId, sessionId)
                .orderByDesc(AiChatMessage::getId)
                .last("LIMIT 1"));
        if (last == null || !"assistant".equals(last.getRole())) {
            return false;
        }
        messageMapper.deleteById(last.getId());
        this.lambdaUpdate()
                .eq(AiChatSession::getSessionId, sessionId)
                .setSql("message_count = message_count - 1")
                .update();
        return true;
    }
}

