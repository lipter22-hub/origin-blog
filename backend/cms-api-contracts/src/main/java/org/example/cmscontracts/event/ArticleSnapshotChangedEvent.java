package org.example.cmscontracts.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 文章快照变更事件（A2，2026-11-16）
 *
 * <h3>为什么需要它</h3>
 * <p>
 * 交互域（评论/通知）需要文章标题、作者ID 来展示评论所属文章、发送评论通知。
 * 拆服务后交互域不能读 {@code cms_article}，也不能在写路径同步调内容域。
 * 因此内容域在文章创建/更新/下架/删除时发本事件，交互域维护
 * {@code cms_article_snapshot} 读模型。
 * </p>
 *
 * <h3>链路</h3>
 * <pre>
 * 内容域（文章 create/update/publish/offline/delete/restore）
 *   → 事务内写 outbox(ARTICLE_SNAPSHOT_CHANGED)
 *   → article.snapshot.exchange / article.snapshot
 *   → 交互域 ArticleSnapshotConsumer
 *   → UPSERT / DELETE cms_article_snapshot(article_id, title, author_id, status)
 * </pre>
 *
 * <h3>幂等</h3>
 * <p>
 * 快照是"最后写赢"：UPSERT 覆盖；删除=DELETE。重复投递无副作用。
 * 事件顺序由 outbox relay 按 id 顺序投递保证。
 * </p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ArticleSnapshotChangedEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 文章ID */
    private Long articleId;

    /** 标题快照 */
    private String title;

    /** 作者ID快照 */
    private Long authorId;

    /** 状态快照：0=草稿 1=已发布 2=已下架 */
    private Integer status;

    /** true=文章被删除（逻辑删除），消费端应删除快照行 */
    private boolean deleted;

    /** 事件发生时间（毫秒时间戳） */
    private long occurredAtMillis;
}
