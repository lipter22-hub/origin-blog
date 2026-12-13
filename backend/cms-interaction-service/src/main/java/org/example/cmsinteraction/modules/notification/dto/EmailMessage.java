package org.example.cmsinteraction.modules.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 邮件通知消息体（RabbitMQ）
 * <p>
 * 关注/评论回复等事件触发 → 发送此消息 → EmailConsumer 消费 → 发送邮件
 * </p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EmailMessage implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 收件人邮箱 */
    private String toEmail;
    /** 收件人用户ID（用于校验通知开关） */
    private Long toUserId;
    /** 邮件主题 */
    private String subject;
    /** 邮件正文 */
    private String content;
}
