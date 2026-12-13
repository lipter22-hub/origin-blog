package org.example.cmsadmin.modules.ai.service;

/**
 * AI 摘要服务接口
 * <p>
 * 调用阿里云 DashScope（通义千问）API，为文章自动生成摘要。
 * 异步执行，不阻塞发布流程。
 * </p>
 */
public interface AiSummaryService {

    /**
     * 异步生成文章摘要
     * <p>
     * 文章发布后，如果用户未手动填写摘要，则调用 AI 自动生成。
     * 生成的摘要写入 cms_article.summary，并标记 summary_ai=1。
     * </p>
     *
     * @param articleId 文章ID
     */
    void generateSummary(Long articleId);
}
