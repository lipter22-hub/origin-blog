package org.example.cmscontent.modules.article.consumer;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmscontent.config.ContentMqConstants;
import org.example.cmscontent.modules.article.entity.Article;
import org.example.cmscontent.modules.article.mapper.ArticleMapper;
import org.example.cmscontracts.event.CommentCountChangedEvent;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 评论数变更消费者（Step 2b-2）
 *
 * <h3>为什么存在</h3>
 * <p>
 * 评论模块以前通过 {@code ArticleService.changeCommentCount(articleId, ±1)} 直接写文章表，
 * 是"交互域写内容域字段"的跨域写。改成事件后：
 * </p>
 * <pre>
 *   评论模块事务 { 评论表变更 + outbox(COMMENT_COUNT_CHANGED) }
 *     → relay 投递 → 本消费者更新 cms_article.comment_count
 * </pre>
 * <p>
 * 这样评论模块不再依赖文章模块，内容域独立部署后接口与语义不变。
 * </p>
 *
 * <h3>幂等与乱序</h3>
 * <ul>
 *   <li>事件带<b>绝对数</b>（权威值），重复投递结果相同 → 幂等</li>
 *   <li>事件带 {@code countedAtMillis}，用 {@code comment_count_synced_at} 比较，
 *       只接受比已同步时间更新的值 → 防止重试乱序把旧计数盖回来</li>
 * </ul>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "cms.content.rabbit.consumers-enabled", havingValue = "true")
@RequiredArgsConstructor
public class CommentCountConsumer {

    private final ArticleMapper articleMapper;
    private final CacheManager cacheManager;

    /**
     * 消费评论数变更事件
     *
     * @param event 评论数变更事件（绝对数 + 计算时间）
     */
    @RabbitListener(queues = ContentMqConstants.COMMENT_COUNT_QUEUE,
            containerFactory = "rabbitListenerContainerFactory")
    public void onCommentCountChanged(CommentCountChangedEvent event) {
        if (event == null || event.getArticleId() == null) {
            return;
        }
        try {
            LocalDateTime countedAt = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(event.getCountedAtMillis()), ZoneId.systemDefault());

            int updated = articleMapper.update(null, new LambdaUpdateWrapper<Article>()
                    .set(Article::getCommentCount, (int) event.getCommentCount())
                    .set(Article::getCommentCountSyncedAt, countedAt)
                    .eq(Article::getId, event.getArticleId())
                    // 只接受"比已同步时间更新"的值：旧事件直接忽略（乱序保护）
                    .and(w -> w.isNull(Article::getCommentCountSyncedAt)
                            .or().le(Article::getCommentCountSyncedAt, countedAt)));

            if (updated == 0) {
                log.info("评论数事件被忽略（文章不存在或事件比已同步值旧）: articleId={}, count={}, countedAt={}",
                        event.getArticleId(), event.getCommentCount(), countedAt);
                return;
            }
            // 文章详情缓存 10 分钟：不清会造成"评论数最多 10 分钟不更新"
            evictArticleDetailCache(event.getArticleId());
            log.debug("评论数已同步: articleId={}, count={}", event.getArticleId(), event.getCommentCount());
        } catch (Exception e) {
            // 规则 35：消费者必须自己吞异常，避免反复重投形成风暴
            log.error("处理评论数变更事件失败: articleId={}, count={}, err={}",
                    event.getArticleId(), event.getCommentCount(), e.getMessage(), e);
        }
    }

    /**
     * 清除文章详情缓存（该缓存 key = 文章 ID，见 ArticleServiceImpl#getPublicArticle）
     *
     * @param articleId 文章ID
     */
    private void evictArticleDetailCache(Long articleId) {
        try {
            Cache cache = cacheManager.getCache("articleDetail");
            if (cache != null) {
                cache.evict(articleId);
            }
        } catch (Exception e) {
            // 清缓存失败不影响数据一致性（只是可能短时间展示旧值）
            log.warn("清除 articleDetail 缓存失败: articleId={}, err={}", articleId, e.getMessage());
        }
    }
}
