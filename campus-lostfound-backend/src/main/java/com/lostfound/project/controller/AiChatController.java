package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.entity.AiChatMessage;
import com.lostfound.project.entity.AiChatSession;
import com.lostfound.project.security.SecurityUtils;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.service.AiChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "AI对话管理")
@RestController
@RequestMapping("/ai-chat")
@RequiredArgsConstructor
public class AiChatController {
    
    private final AiChatService aiChatService;
    
    @Operation(summary = "创建对话会话")
    @PostMapping("/session")
    public Result<AiChatSession> createSession(@RequestBody Map<String, String> params) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) throw new CustomException("401", "请先登录");
        String sessionId = params.get("sessionId");
        String model = params.getOrDefault("model", "deepseek");
        
        AiChatSession session = aiChatService.createSession(userId, sessionId, model);
        return Result.success(session);
    }
    
    @Operation(summary = "获取用户所有对话")
    @GetMapping("/sessions")
    public Result<List<AiChatSession>> getUserSessions() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) throw new CustomException("401", "请先登录");
        List<AiChatSession> sessions = aiChatService.getUserSessions(userId);
        return Result.success(sessions);
    }
    
    @Operation(summary = "获取对话消息")
    @GetMapping("/messages/{sessionId}")
    public Result<List<AiChatMessage>> getSessionMessages(@PathVariable String sessionId) {
        requireOwnedSession(sessionId);
        List<AiChatMessage> messages = aiChatService.getSessionMessages(sessionId);
        return Result.success(messages);
    }
    
    @Operation(summary = "更新对话标题")
    @PutMapping("/session/title")
    public Result<Void> updateSessionTitle(@RequestBody Map<String, String> params) {
        String sessionId = params.get("sessionId");
        String title = params.get("title");
        requireOwnedSession(sessionId);
        if (title == null || title.isBlank() || title.length() > 30) throw new CustomException("标题须为1-30字");
        
        boolean success = aiChatService.updateSessionTitle(sessionId, title);
        return success ? Result.success() : Result.error("更新失败");
    }
    
    @Operation(summary = "删除对话")
    @DeleteMapping("/session/{sessionId}")
    public Result<Void> deleteSession(@PathVariable String sessionId) {
        requireOwnedSession(sessionId);
        boolean success = aiChatService.deleteSession(sessionId);
        return success ? Result.success() : Result.error("删除失败");
    }
    
    @Operation(summary = "保存消息")
    @PostMapping("/message")
    public Result<Void> saveMessage(@RequestBody Map<String, String> params) {
        String sessionId = params.get("sessionId");
        String role = params.get("role");
        String content = params.get("content");
        requireOwnedSession(sessionId);
        if (!"user".equals(role) || content == null || content.isBlank() || content.length() > 2000
                || content.contains("<!--LF_AGENT:") || content.contains("<!--LF_CARDS:"))
            throw new CustomException("此接口仅允许保存用户的普通消息");
        
        boolean success = aiChatService.saveMessage(sessionId, role, content);
        return success ? Result.success() : Result.error("保存失败");
    }

    private void requireOwnedSession(String sessionId) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) throw new CustomException("401", "请先登录");
        AiChatSession session = aiChatService.getOne(com.baomidou.mybatisplus.core.toolkit.Wrappers.<AiChatSession>lambdaQuery()
                .eq(AiChatSession::getSessionId, sessionId));
        if (session == null || !userId.equals(session.getUserId())) throw new CustomException("403", "无权访问此会话");
    }
}

