package org.example.cmsinteraction.modules.readhistory.service;

import org.example.cmsinteraction.modules.readhistory.entity.ReadHistory;

import java.util.List;
import java.util.Map;

/**
 * 阅读历史 Service 接口
 */
public interface ReadHistoryService {

    /**
     * 记录一次阅读（由 {@code ArticleReadConsumer} 在消费事件时调用）
     *
     * <p>文章标题/封面是事件带来的<b>读时快照</b>：本域不再 JOIN cms_article，
     * 这样交互域与内容域之间没有跨域 SQL。</p>
     *
     * @param userId       用户ID（未登录则不记录）
     * @param articleId    文章ID
     * @param articleTitle 文章标题快照
     * @param articleCover 文章封面快照（可为 null）
     * @param readTime     阅读时间（事件时间，用于唯一键去重）
     */
    void recordRead(Long userId, Long articleId, String articleTitle, String articleCover,
                    java.time.LocalDateTime readTime);

    /**
     * 获取用户最近阅读的文章列表（去重，每篇只保留最近一次）
     *
     * @param userId 用户ID
     * @param limit  返回条数
     * @return 阅读历史列表 [{ id, title, cover, last_read }]
     */
    List<Map<String, Object>> getRecentReads(Long userId, int limit);

    /**
     * 清空用户全部阅读历史
     *
     * @param userId 用户ID
     */
    void clearHistory(Long userId);
}
