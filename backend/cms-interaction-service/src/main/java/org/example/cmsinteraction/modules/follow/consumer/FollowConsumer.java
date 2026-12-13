package org.example.cmsinteraction.modules.follow.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsinteraction.common.config.RabbitMQConfig;
import org.example.cmsinteraction.modules.follow.dto.FollowMessage;
import org.example.cmsinteraction.modules.notification.dto.EmailMessage;
import org.example.cmsinteraction.modules.notification.service.NotificationService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * 关注通知消费者
 * <p>
 * 消费 follow.queue 消息，创建 type=7 通知（被关注通知）
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "cms.interaction.consumers-enabled", havingValue = "true")
public class FollowConsumer {

    private final NotificationService notificationService;
    private final RabbitTemplate rabbitTemplate;

    @RabbitListener(queues = RabbitMQConfig.FOLLOW_QUEUE, containerFactory = "rabbitListenerContainerFactory")
    public void handleFollow(FollowMessage message) {
        log.info("收到关注消息: follower={}, followed={}", message.getFollowerNickname(), message.getFollowedUserId());

        // 阶段 1.5：不再自己拼 Notification（type=7 / isRead / 标题文案），
        // 也不再自己调 pushService —— 通知域负责"存 + 推"
        notificationService.notifyNewFollower(message.getFollowedUserId(), message.getFollowerNickname());

        // 发送邮件通知
        EmailMessage emailMsg = new EmailMessage();
        emailMsg.setToUserId(message.getFollowedUserId());
        emailMsg.setSubject("新的关注");
        emailMsg.setContent("<b>" + message.getFollowerNickname() + "</b> 刚刚关注了你，快去你的个人主页看看吧。");
        rabbitTemplate.convertAndSend(RabbitMQConfig.EMAIL_EXCHANGE,
                RabbitMQConfig.EMAIL_ROUTING_KEY, emailMsg);

        log.info("关注通知已创建: userId={}, followerNickname={}", message.getFollowedUserId(), message.getFollowerNickname());
    }
}