package org.example.cmscontracts.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 评论数变更事件（Step 2b-2）
 *
 * <h3>为什么用「绝对数」而不是 delta</h3>
 * <p>
 * 评论增删/禁用会触发文章 {@code comment_count} 变化。若事件只带 +1/-1，
 * 消息重投一次就永久漂移（至少一次投递语义无法保证只应用一次）。
 * 所以评论域在事务内算出<b>权威值</b>（status=1 的评论数）后发绝对数，
 * 内容域直接覆盖写入 —— 天然幂等。
 * </p>
 *
 * <h3>乱序保护</h3>
 * <p>
 * outbox relay 按行 id 顺序投递，但失败重试可能让后行先到。
 * 事件带 {@code countedAtMillis}，内容域用 {@code cms_article.comment_count_synced_at} 比较，
 * 只接受更新的值，旧事件直接忽略。
 * </p>
 *
 * <h3>归属</h3>
 * <p>
 * 发布方 = 交互域（评论）；消费方 = 内容域（文章）。事件类放 contracts，跨服务共享。
 * </p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CommentCountChangedEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 文章 ID */
    private Long articleId;

    /** 评论数权威值（该文章 status=1 且未删除的评论数） */
    private long commentCount;

    /** 计算时间（epoch millis，用于消费端防乱序） */
    private long countedAtMillis;
}
