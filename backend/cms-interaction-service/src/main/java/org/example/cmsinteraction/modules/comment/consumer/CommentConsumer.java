package org.example.cmsinteraction.modules.comment.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsinteraction.common.config.RabbitMQConfig;
import org.example.cmsinteraction.modules.comment.dto.CommentMessage;
import org.example.cmsinteraction.modules.notification.dto.EmailMessage;
import org.example.cmsinteraction.modules.notification.service.NotificationService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * 评论消息消费者
 * <p>
 * 监听 RabbitMQ 的 comment.queue，当有新评论/回复时异步创建通知记录。
 * 通知类型 type=2（评论回复），通知目标为被回复用户或文章作者
 * </p>
 * <p>
 * 注意：必须显式指定 containerFactory = "rabbitListenerContainerFactory"，
 * 使用 Jackson2JsonMessageConverter 进行 JSON 反序列化，
 * 否则默认的 SimpleMessageConverter 无法正确解析 JSON 消息体
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "cms.interaction.consumers-enabled", havingValue = "true")
public class CommentConsumer {

    private final NotificationService notificationService;
    private final RabbitTemplate rabbitTemplate;

    /**
     * 处理评论消息，创建通知记录
     * <p>
     * 从 CommentMessage 中提取评论信息，构建 Notification 实体并保存：
     * <ul>
     *   <li>type=2 表示"评论回复"类型通知</li>
     *   <li>通知内容格式："{评论者昵称} 在文章《{文章标题}》中回复了你：{评论摘要}"</li>
     *   <li>isRead=0 表示未读</li>
     * </ul>
     * </p>
     *
     * @param message 评论消息体（由 CommentServiceImpl 在事务中发送）
     */
    @RabbitListener(queues = RabbitMQConfig.COMMENT_QUEUE, containerFactory = "rabbitListenerContainerFactory")
    public void handleComment(CommentMessage message) {
        log.info("收到评论消息: commentId={}, articleId={}, commenter={}, replyTo={}",
                message.getCommentId(), message.getArticleId(),
                message.getCommenterNickname(), message.getReplyToUserId());

        // 阶段 1.5：不再自己拼 Notification（type=2 / isRead / likeCount / 标题文案），
        // 也不再自己调 pushService —— 通知域负责"存 + 推"
        notificationService.notifyCommentReply(message.getReplyToUserId(), message.getArticleId(),
                message.getCommenterNickname(), message.getArticleTitle(), message.getContentSnippet());

        // 发送邮件通知（仅回复时，replyToUserId != null）
        if (message.getReplyToUserId() != null) {
            EmailMessage emailMsg = new EmailMessage();
            emailMsg.setToUserId(message.getReplyToUserId());
            emailMsg.setSubject("评论回复通知");
            emailMsg.setContent("<b>" + message.getCommenterNickname() + "</b>"
                    + " 在文章《" + message.getArticleTitle() + "》中回复了你：<br><br>"
                    + "<i>「" + message.getContentSnippet() + "」</i>");
            rabbitTemplate.convertAndSend(RabbitMQConfig.EMAIL_EXCHANGE,
                    RabbitMQConfig.EMAIL_ROUTING_KEY, emailMsg);
        }

        log.info("评论通知已创建: replyToUserId={}, commentId={}",
                message.getReplyToUserId(), message.getCommentId());
    }
}