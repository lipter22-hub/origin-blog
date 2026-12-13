package org.example.cmsinteraction.modules.comment.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评论精简信息（供"最新评论提醒"这类跨模块场景）
 *
 * <p>
 * <b>刻意不含 {@code content}</b>：AI 助手的 {@code getRecentComments} 工具
 * 在描述里明确写了"不返回评论内容"（避免把用户原文喂给模型并展示出来）。
 * DTO 里没有这个字段，就从结构上保证了不会误传。
 * </p>
 */
@Data
public class CommentBriefDTO {

    /** 评论ID */
    private Long id;

    /** 所属文章ID */
    private Long articleId;

    /** 评论者用户ID */
    private Long userId;

    /** 父评论ID：null 表示顶层评论，非 null 表示是回复 */
    private Long parentId;

    /** 评论时间 */
    private LocalDateTime createTime;
}
