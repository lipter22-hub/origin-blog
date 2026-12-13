package org.example.cmsinteraction.modules.comment.dto;

import lombok.Data;

/**
 * 供 AI 审核/情感分析读取的评论内容
 *
 * <p>
 * 只有 id 和 content 两个字段。审核场景只需要"这句话是什么"，
 * 不需要评论者、文章、点赞数这些 —— 审核逻辑不关心它们。
 * </p>
 * <p>
 * ⚠️ {@code content} 是用户输入的原文，AI 模块必须自己负责脱敏/截断，
 * 这个 DTO 不做加工。
 * </p>
 */
@Data
public class CommentAuditDTO {

    /** 评论ID */
    private Long id;

    /** 评论正文（HTML 片段，调用方需自行 stripHtml） */
    private String content;
}
