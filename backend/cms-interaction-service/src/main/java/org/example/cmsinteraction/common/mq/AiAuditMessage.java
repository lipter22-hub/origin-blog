package org.example.cmsinteraction.common.mq;

import lombok.Data;

import java.io.Serializable;

/**
 * AI 审核任务消息
 *
 * <h3>为什么这个类放在 common，而不是 ai 模块的 dto 包里</h3>
 * <p>
 * 项目的惯例是"消息体放在它归属模块的 dto 包里"（例如
 * {@code comment/dto/CommentMessage}、{@code follow/dto/FollowMessage}）。
 * 但这一条消息<b>必须放 common</b>，原因是它要同时被两边引用：
 * </p>
 * <ul>
 *   <li><b>发布方</b>：评论模块（评论保存后）、文章相关流程（文章发布后）</li>
 *   <li><b>消费方</b>：AI 模块</li>
 * </ul>
 * <p>
 * 如果放在 {@code ai/dto}，评论模块就得 {@code import org.example.cmsinteraction.modules.ai.dto...}，
 * 于是"comment → ai"这条依赖又回来了 —— 那正是这次改造要消除的环。
 * 放在 common 里，双方都只依赖 common（公共词汇），彼此之间没有依赖。
 * </p>
 *
 * <h3>字段设计</h3>
 * <p>
 * 只传 {@code scene / action / targetId} 三个值，<b>不传内容正文</b>：
 * 消息体越小越好（正文是 longtext，几 KB 到几十 KB），
 * 消费方拿着 ID 自己去读即可（它本来就有权限读）。
 * </p>
 * <p>
 * 这也避免了"消息里的内容已经过期"的问题：审核的是数据库里<b>当前</b>的内容。
 * </p>
 */
@Data
public class AiAuditMessage implements Serializable {

    /** 序列化版本号（RabbitMQ 消息体规范，见 CLAUDE.md） */
    private static final long serialVersionUID = 1L;

    /** 场景：评论 */
    public static final String SCENE_COMMENT = "comment";

    /** 场景：文章 */
    public static final String SCENE_ARTICLE = "article";

    /** 动作：内容审核（判断违规风险） */
    public static final String ACTION_AUDIT = "audit";

    /** 动作：情感分析（仅评论有） */
    public static final String ACTION_SENTIMENT = "sentiment";

    /** 场景，取值见 {@link #SCENE_COMMENT} / {@link #SCENE_ARTICLE} */
    private String scene;

    /** 动作，取值见 {@link #ACTION_AUDIT} / {@link #ACTION_SENTIMENT} */
    private String action;

    /** 目标ID：scene=comment 时是评论ID，scene=article 时是文章ID */
    private Long targetId;

    /**
     * 无参构造（Jackson 反序列化需要）
     */
    public AiAuditMessage() {
    }

    /**
     * 全参构造
     *
     * @param scene    场景
     * @param action   动作
     * @param targetId 目标ID
     */
    public AiAuditMessage(String scene, String action, Long targetId) {
        this.scene = scene;
        this.action = action;
        this.targetId = targetId;
    }

    /**
     * 构造"评论审核"消息
     *
     * @param commentId 评论ID
     * @return 消息
     */
    public static AiAuditMessage commentAudit(Long commentId) {
        return new AiAuditMessage(SCENE_COMMENT, ACTION_AUDIT, commentId);
    }

    /**
     * 构造"评论情感分析"消息
     *
     * @param commentId 评论ID
     * @return 消息
     */
    public static AiAuditMessage commentSentiment(Long commentId) {
        return new AiAuditMessage(SCENE_COMMENT, ACTION_SENTIMENT, commentId);
    }

    /**
     * 构造"文章审核"消息
     *
     * @param articleId 文章ID
     * @return 消息
     */
    public static AiAuditMessage articleAudit(Long articleId) {
        return new AiAuditMessage(SCENE_ARTICLE, ACTION_AUDIT, articleId);
    }
}
