package org.example.cmsinteraction.modules.comment.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.utils.RedisLockHelper;
import org.example.cmsinteraction.modules.comment.service.CommentCountReconciler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * 评论数对账定时任务（B1）
 *
 * <h3>为什么加分布式锁</h3>
 * <p>
 * {@code @Scheduled} 在每个实例都会触发；对账会写一批 outbox 事件，
 * 多实例同时跑就是重复事件（消费端幂等所以不致命，但没必要浪费）。
 * 用 Redis 锁保证同一时刻只有一个实例执行。
 * </p>
 *
 * <h3>运行参数（可配置）</h3>
 * <pre>
 *   cms.comment.reconcile.initial-delay-ms: 60000     # 启动 1 分钟后首次执行
 *   cms.comment.reconcile.fixed-delay-ms:   86400000  # 之后每天一次
 * </pre>
 * <p>
 * 首次延迟给"启动期其它初始化"留时间；E2E 时可临时调小验证。
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "cms.interaction.consumers-enabled", havingValue = "true")
public class CommentCountReconciliationTask {

    private static final String LOCK_KEY = "lock:comment:count-reconcile";
    private static final Duration LOCK_TTL = Duration.ofMinutes(5);

    private final RedisLockHelper lockHelper;
    private final CommentCountReconciler reconciler;

    /**
     * 定时对账入口
     */
    @Scheduled(
            initialDelayString = "${cms.comment.reconcile.initial-delay-ms:60000}",
            fixedDelayString = "${cms.comment.reconcile.fixed-delay-ms:86400000}")
    public void reconcile() {
        boolean executed = lockHelper.runWithLock(LOCK_KEY, LOCK_TTL, () -> {
            try {
                reconciler.reconcile();
            } catch (Exception e) {
                // 定时任务不能把线程抛死：记录后等下一轮
                log.error("评论数对账失败: {}", e.getMessage(), e);
            }
        });
        if (!executed) {
            log.debug("评论数对账本轮被其它实例持有锁，跳过");
        }
    }
}