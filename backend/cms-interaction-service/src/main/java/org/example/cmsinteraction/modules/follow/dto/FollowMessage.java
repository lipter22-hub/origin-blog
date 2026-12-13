package org.example.cmsinteraction.modules.follow.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 关注通知消息体（RabbitMQ）
 * <p>
 * A 关注了 B → 发送此消息 → FollowConsumer 消费 → 写入 cms_notification（type=7）
 * </p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FollowMessage implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 关注者ID */
    private Long followerId;
    /** 关注者昵称 */
    private String followerNickname;
    /** 被关注者ID（接收通知的人） */
    private Long followedUserId;
}
