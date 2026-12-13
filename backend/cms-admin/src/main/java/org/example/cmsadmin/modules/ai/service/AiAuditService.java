package org.example.cmsadmin.modules.ai.service;

/**
 * AI 审核服务接口
 * <p>
 * 对用户提交的评论和文章内容进行 AI 风险审核，判断是否包含违规信息。
 * 异步执行，结果写入 ai_risk 字段。
 * </p>
 */
public interface AiAuditService {

    void auditComment(Long commentId);

    void auditArticle(Long articleId);

    /**
     * 异步分析评论情感倾向（正面/负面/中性）
     *
     * @param commentId 评论ID
     */
    void analyzeSentiment(Long commentId);
}
