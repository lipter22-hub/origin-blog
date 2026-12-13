package org.example.cmscontracts.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 关注关系变更事件（Step 2b-5 / A1，2026-11-16）
 *
 * <h3>为什么需要它</h3>
 * <p>
 * Step 3 把文章/公开接口搬进 content-service 后，内容域不能读 {@code cms_user_follow}，
 * 也不能为"关注流"同步反向调交互域（读路径强依赖）。因此内容域维护
 * {@code followed_author} 投影表（CQRS 读模型），由本事件异步刷新。
 * </p>
 *
 * <h3>链路</h3>
 * <pre>
 * follow 模块（交互域）关注/取关
 *   → 事务内写 outbox(FOLLOW_CHANGED)
 *   → MQ exchange follow.changed.exchange / routing follow.changed
 *   → content-service FollowChangedConsumer
 *   → INSERT/DELETE cms_content.followed_author(follower_id, author_id)
 * </pre>
 *
 * <h3>幂等</h3>
 * <p>
 * 投影操作天然幂等：关注=UPSERT（唯一键 follower_id+author_id），取关=DELETE。
 * 重复投递不会产生重复行；事件顺序由 outbox relay 按 id 顺序投递保证。
 * </p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FollowChangedEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 关注者（粉丝）用户ID */
    private Long followerId;

    /** 被关注者（作者）用户ID */
    private Long authorId;

    /** true=关注；false=取关 */
    private boolean following;

    /** 事件发生时间（毫秒时间戳），用于排查与投影表记录 */
    private long occurredAtMillis;
}
