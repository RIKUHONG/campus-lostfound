package com.lostfound.project.websocket;

import com.lostfound.project.entity.User;
import com.lostfound.project.service.UserService;
import com.lostfound.project.utils.JwtUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

/**
 * /ws/notify 握手鉴权拦截器：浏览器 WebSocket 无法携带自定义请求头，
 * 登录态以 query 参数 token 传递；校验通过才放行并把 userId 写入会话属性
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotifyHandshakeInterceptor implements HandshakeInterceptor {

    public static final String ATTR_USER_ID = "userId";

    private final UserService userService;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        String token = UriComponentsBuilder.fromUri(request.getURI()).build()
                .getQueryParams().getFirst("token");
        if (token == null || token.isBlank()) {
            log.warn("[WS] 握手拒绝：缺少 token 参数，remote={}", request.getRemoteAddress());
            return false;
        }
        Long userId;
        try {
            if (!JwtUtils.verify(token)) {
                log.warn("[WS] 握手拒绝：token 无效或已过期");
                return false;
            }
            userId = Long.valueOf(JwtUtils.getUserId(token));
        } catch (Exception e) {
            log.warn("[WS] 握手拒绝：token 解析异常：{}", e.getMessage());
            return false;
        }
        User user = userService.getById(userId);
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            log.warn("[WS] 握手拒绝：用户不存在或已停用，userId={}", userId);
            return false;
        }
        attributes.put(ATTR_USER_ID, userId);
        log.info("[WS] 握手成功：userId={}", userId);
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // 握手结果由 Handler 连接回调继续处理，这里无需额外动作
    }
}
