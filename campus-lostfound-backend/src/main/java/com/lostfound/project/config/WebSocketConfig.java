package com.lostfound.project.config;

import com.lostfound.project.websocket.NotifyHandshakeInterceptor;
import com.lostfound.project.websocket.NotifyWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

/**
 * WebSocket 配置：/ws/notify 站内通知端点
 * 采用 WebSocketConfigurer + TextWebSocketHandler（非独立 @ServerEndpoint），
 * Handler 作为 Spring Bean 可直接注入 Service；
 * 容器空闲超时 90s（3 个心跳周期）与 Handler 定时清理双保险
 */
@Configuration
@EnableWebSocket
@EnableScheduling
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    public static final String NOTIFY_ENDPOINT = "/ws/notify";

    private final NotifyWebSocketHandler notifyWebSocketHandler;
    private final NotifyHandshakeInterceptor notifyHandshakeInterceptor;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(notifyWebSocketHandler, NOTIFY_ENDPOINT)
                .addInterceptors(notifyHandshakeInterceptor)
                .setAllowedOrigins("*");
    }

    @Bean
    public ServletServerContainerFactoryBean createWebSocketContainer() {
        ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
        container.setMaxSessionIdleTimeout(90_000L);
        container.setMaxTextMessageBufferSize(8_192);
        return container;
    }
}
