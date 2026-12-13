package org.example.cmsinteraction.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket STOMP 配置（阶段 4.3：随通知模块从主站迁移）。
 *
 * <p>前端通过 SockJS 连接 /ws 端点，订阅 /user/queue/notifications 接收个人通知。
 * 后端通过 {@code SimpMessagingTemplate.convertAndSendToUser(...)} 推送。</p>
 */
@Configuration
@EnableWebSocketMessageBroker
public class InteractionWebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // 启用内置消息代理：/topic 广播，/queue 点对点
        config.enableSimpleBroker("/topic", "/queue");
        // 客户端发送消息到服务器的前缀
        config.setApplicationDestinationPrefixes("/app");
        // 点对点前缀（默认 /user）
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // SockJS 端点，前端通过 /ws 连接
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")
                .withSockJS();
    }
}
