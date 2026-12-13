package org.example.cmsinteraction.modules.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsinteraction.modules.notification.entity.Notification;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * WebSocket 通知推送服务 — 通知入库后实时推送给对应用户。
 * <p>
 * 被 LikeConsumer / CommentConsumer / FollowConsumer / AuditConsumer 调用，
 * 将新通知通过 STOMP 推送到 /user/{userId}/queue/notifications。
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationPushService {

    private final SimpMessagingTemplate messagingTemplate;

    /** 推送单条通知 */
    public void push(Notification notification) {
        if (notification == null || notification.getUserId() == null) return;
        Map<String, Object> payload = buildPayload(notification);
        messagingTemplate.convertAndSendToUser(
                String.valueOf(notification.getUserId()),
                "/queue/notifications",
                payload);
        log.info("WebSocket 通知已推送: userId={}, type={}, id={}",
                notification.getUserId(), notification.getType(), notification.getId());
    }

    private Map<String, Object> buildPayload(Notification n) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", n.getId());
        payload.put("type", n.getType());
        payload.put("title", n.getTitle());
        payload.put("content", n.getContent());
        payload.put("articleId", n.getArticleId());
        payload.put("createTime", n.getCreateTime() != null ? n.getCreateTime().toString() : null);
        return payload;
    }
}
