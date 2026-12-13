package org.example.cmsinteraction.modules.comment.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 评论消息体，用于 RabbitMQ 异步通知
 * <p>
 * 当用户发表评论或回复时，通过 RabbitMQ 将此消息发送给 CommentConsumer，
 * 由消费者创建 Notification(type=2) 通知被回复用户或文章作者
 * </p>
 * <p>
 * 必须实现 Serializable 并声明 serialVersionUID，以确保 Jackson2JsonMessageConverter
 * 能正确序列化/反序列化（否则会因版本不匹配导致反序列化失败）
 * </p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CommentMessage implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 评论ID */
    private Long commentId;

    /** 文章ID */
    private Long articleId;

    /** 文章标题（用于通知内容展示） */
    private String articleTitle;

    /** 评论者用户ID */
    private Long commenterUserId;

    /** 评论者昵称（用于通知内容展示） */
    private String commenterNickname;

    /** 被回复的用户ID（通知目标） */
    private Long replyToUserId;

    /** 评论内容摘要（最多50字，超出部分截断加 "..."） */
    private String contentSnippet;
}