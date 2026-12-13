package org.example.cmsinteraction.modules.readhistory.service.Impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsinteraction.modules.readhistory.entity.ReadHistory;
import org.example.cmsinteraction.modules.readhistory.mapper.ReadHistoryMapper;
import org.example.cmsinteraction.modules.readhistory.service.ReadHistoryService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 阅读历史 Service 实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReadHistoryServiceImpl extends ServiceImpl<ReadHistoryMapper, ReadHistory>
        implements ReadHistoryService {

    /**
     * 记录阅读历史（事件消费者调用）
     * <p>
     * 通过 UNIQUE KEY (user_id, article_id, read_time) 防止同一秒重复记录；
     * 标题/封面使用事件带来的读时快照，查询不再 JOIN cms_article。
     * </p>
     */
    @Override
    public void recordRead(Long userId, Long articleId, String articleTitle, String articleCover,
                           LocalDateTime readTime) {
        if (userId == null || articleId == null) {
            return;
        }
        try {
            ReadHistory history = new ReadHistory();
            history.setUserId(userId);
            history.setArticleId(articleId);
            history.setArticleTitle(articleTitle);
            history.setArticleCover(articleCover);
            history.setReadTime(readTime != null ? readTime : LocalDateTime.now());
            save(history);
        } catch (Exception e) {
            // UNIQUE KEY 冲突时静默忽略（同一秒重复访问同一文章不重复记录）
            log.debug("阅读记录跳过（可能重复）: userId={}, articleId={}", userId, articleId);
        }
    }

    @Override
    public List<Map<String, Object>> getRecentReads(Long userId, int limit) {
        return baseMapper.selectRecentReads(userId, limit);
    }

    @Override
    public void clearHistory(Long userId) {
        remove(new LambdaQueryWrapper<ReadHistory>().eq(ReadHistory::getUserId, userId));
    }
}
