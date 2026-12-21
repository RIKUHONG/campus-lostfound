package com.lostfound.project.websocket;

import com.lostfound.project.utils.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * /ws/notify 会话管理：userId → 会话集合（同一账号多标签页各持一条连接）；
 * 服务端每 25s 心跳 ping，连续 3 个周期（90s）无客户端活动即清理会话；
 * 推送失败仅关闭对应连接，绝不影响已落库的通知
 */
@Slf4j
@Component
public class NotifyWebSocketHandler extends TextWebSocketHandler {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final long IDLE_LIMIT_MS = 90_000L;
    private static final String EVENT_PING = "ping";
    private static final String EVENT_PONG = "pong";

    /** ConcurrentWebSocketSessionDecorator：单会话串行发送 + 缓冲上限，慢客户端超限自动关闭 */
    private final Map<Long, Set<WebSocketSession>> userSessions = new ConcurrentHashMap<>();
    private final Map<String, Long> lastActive = new ConcurrentHashMap<>();

    // ==================== 连接生命周期 ====================

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Long userId = userId(session);
        if (userId == null) {
            closeQuietly(session, CloseStatus.POLICY_VIOLATION);
            return;
        }
        userSessions.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(session);
        touch(session);
        log.info("[WS] 连接建立：userId={}，sessionId={}，当前在线连接 {} 条",
                userId, session.getId(), totalSessions());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long userId = userId(session);
        if (userId != null) {
            Set<WebSocketSession> sessions = userSessions.get(userId);
            if (sessions != null) {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    userSessions.remove(userId, sessions);
                }
            }
        }
        lastActive.remove(session.getId());
        log.info("[WS] 连接关闭：userId={}，status={}，剩余在线连接 {} 条",
                userId, status, totalSessions());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        touch(session);
        // 客户端心跳/链路探测统一以 pong 应答，业务通知全部由服务端单向推送
        if (message.getPayloadLength() > 0 && message.getPayload().contains(EVENT_PING)) {
            sendRaw(session, "{\"event\":\"" + EVENT_PONG + "\"}");
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable error) {
        log.info("[WS] 传输异常：sessionId={}，{}，即将清理", session.getId(), error.getMessage());
        closeQuietly(session, CloseStatus.SERVER_ERROR);
    }

    // ==================== 心跳与超时清理 ====================

    /** 每 25s 向全部在线连接发 ping；90s 无任何客户端活动的连接直接清理 */
    @Scheduled(fixedDelay = 25_000L)
    public void heartbeat() {
        userSessions.forEach((userId, sessions) -> {
            for (WebSocketSession session : sessions) {
                Long active = lastActive.get(session.getId());
                if (active == null || System.currentTimeMillis() - active > IDLE_LIMIT_MS) {
                    log.info("[WS] 心跳超时清理：userId={}，sessionId={}", userId, session.getId());
                    closeQuietly(session, CloseStatus.GOING_AWAY);
                    continue;
                }
                sendRaw(session, "{\"event\":\"" + EVENT_PING + "\"}");
            }
        });
    }

    // ==================== 对外推送 ====================

    public boolean isOnline(Long userId) {
        Set<WebSocketSession> sessions = userSessions.get(userId);
        return sessions != null && !sessions.isEmpty();
    }

    /**
     * 向指定用户全部连接推送一条通知事件；
     * 任何 IOException 只清理连接并返回，调用方（NotificationService）的落库结果不受影响
     */
    public void pushNotification(Long userId, Long id, String type, String typeLabel, String title,
                                 String content, String bizType, Long bizId, LocalDateTime time) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("id", id);
        payload.put("type", type);
        payload.put("typeLabel", typeLabel);
        payload.put("title", title);
        payload.put("content", content);
        payload.put("bizType", bizType);
        payload.put("bizId", bizId);
        payload.put("isRead", 0);
        payload.put("time", time == null ? null : TIME_FORMAT.format(time));

        Map<String, Object> frame = new HashMap<>();
        frame.put("event", "notify");
        frame.put("data", payload);
        sendToUser(userId, JsonUtils.toJson(frame));
    }

    public void sendToUser(Long userId, String json) {
        Set<WebSocketSession> sessions = userSessions.get(userId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        for (WebSocketSession session : sessions) {
            sendRaw(session, json);
        }
    }

    public int onlineUsers() {
        return userSessions.size();
    }

    // ==================== 内部工具 ====================

    private void sendRaw(WebSocketSession session, String json) {
        if (session == null || !session.isOpen()) {
            return;
        }
        try {
            synchronized (session) {
                session.sendMessage(new TextMessage(json));
            }
        } catch (IOException | IllegalStateException e) {
            log.info("[WS] 推送失败，清理连接：sessionId={}，{}", session.getId(), e.getMessage());
            closeQuietly(session, CloseStatus.SERVER_ERROR);
        }
    }

    private void touch(WebSocketSession session) {
        lastActive.put(session.getId(), System.currentTimeMillis());
    }

    private Long userId(WebSocketSession session) {
        Object userId = session.getAttributes().get(NotifyHandshakeInterceptor.ATTR_USER_ID);
        return userId instanceof Long id ? id : null;
    }

    private void closeQuietly(WebSocketSession session, CloseStatus status) {
        try {
            session.close(status);
        } catch (IOException ignored) {
            // 关闭失败由 afterConnectionClosed / 定时心跳兜底清理
        }
        lastActive.remove(session.getId());
    }

    private int totalSessions() {
        return userSessions.values().stream().mapToInt(Set::size).sum();
    }
}
