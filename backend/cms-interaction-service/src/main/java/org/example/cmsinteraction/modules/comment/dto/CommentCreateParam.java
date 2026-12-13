package org.example.cmsinteraction.modules.comment.dto;

import lombok.Data;

/**
 * 创建评论的入参
 *
 * <h3>为什么不再让 Controller 传 {@code Comment} 实体</h3>
 * <p>
 * 改造前 {@code PublicCommentController.createComment} 是这么写的：
 * </p>
 * <pre>
 * Comment comment = new Comment();
 * comment.setArticleId(...); comment.setContent(...);
 * Comment saved = commentService.createComment(comment);
 * </pre>
 * <p>
 * 问题有两个：
 * </p>
 * <ol>
 *   <li><b>客户端能塞的字段没有上限</b>：{@code Comment} 有 12 个字段，
 *       请求体只要能反序列化进来，就能带 {@code status / deleted / auditorId / aiRisk}。
 *       当前靠 Service 里几行覆盖挡住，属于"靠人记得"的安全。</li>
 *   <li><b>BFF 必须认识 {@code cms_comment} 的实体</b>，拆服务时这个类型过不去。</li>
 * </ol>
 * <p>
 * 这个 DTO 只保留"发评论时客户端真的该决定"的四件事。
 * </p>
 */
@Data
public class CommentCreateParam {

    /** 文章ID（必填） */
    private Long articleId;

    /** 评论内容（必填） */
    private String content;

    /** 父评论ID：null 表示一级评论，非 null 表示回复 */
    private Long parentId;

    /** 被回复的用户ID（用于 @ 提醒；回复时可选） */
    private Long replyToUserId;
}
