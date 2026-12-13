package org.example.cmsinteraction.modules.comment.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsinteraction.common.config.RabbitMQConfig;
import org.example.cmsinteraction.common.event.EventPublisher;
import org.example.cmsinteraction.modules.comment.entity.Comment;
import org.example.cmsinteraction.modules.comment.mapper.CommentMapper;
import org.example.cmscontracts.event.CommentCountChangedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * 评论数对账器（B1，2026-11-16 复审新增）
 *
 * <h3>为什么需要</h3>
 * <p>
 * 评论数改成事件驱动后，除非 outbox/MQ/消费者整条链路完全可靠，否则可能出现漂移
 * （例如事件被长期丢弃、人工改库）。定时对账是"事件驱动 + 兜底修正"的标准搭配：
 * 评论域（权威方）周期性把所有文章的评论数<b>重新计算并发一次绝对值事件</b>，
 * 内容域按时间戳覆盖写入 —— 与正常事件走同一条链路，不需要跨域读文章表。
 * </p>
 *
 * <h3>为什么是"全量重发"而不是"只发差异"</h3>
 * <p>
 * 要判断差异就得读内容域的 {@code comment_count}（跨域读）。全量重发只读自己的评论表，
 * 文章数/评论数在可接受规模内（当前 28 篇文章），代价很小；内容域覆盖写同值时无副作用。
 * 规模变大后可改为"只发最近 N 天有变动的文章"。
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CommentCountReconciler {

    private final CommentMapper commentMapper;
    private final EventPublisher eventPublisher;

    /**
     * 重算所有有评论文章的评论数，并各发一条绝对值事件（一个事务内批量写 outbox）
     *
     * @return 处理的文章数
     */
    @Transactional
    public int reconcile() {
        List<Map<String, Object>> rows = commentMapper.selectMaps(new QueryWrapper<Comment>()
                .select("article_id AS articleId", "COUNT(*) AS cnt")
                .eq("status", 1)
                .eq("deleted", 0)
                .groupBy("article_id"));

        long now = System.currentTimeMillis();
        int count = 0;
        for (Map<String, Object> row : rows) {
            Object articleIdObj = row.get("articleId");
            Object cntObj = row.get("cnt");
            if (articleIdObj == null) {
                continue;
            }
            long articleId = ((Number) articleIdObj).longValue();
            long cnt = ((Number) cntObj).longValue();
            eventPublisher.publish(
                    "COMMENT_COUNT_CHANGED",
                    RabbitMQConfig.COMMENT_COUNT_EXCHANGE,
                    RabbitMQConfig.COMMENT_COUNT_ROUTING_KEY,
                    new CommentCountChangedEvent(articleId, cnt, now));
            count++;
        }
        log.info("评论数对账完成：{} 篇文章已重新发布权威计数事件", count);
        return count;
    }
}
