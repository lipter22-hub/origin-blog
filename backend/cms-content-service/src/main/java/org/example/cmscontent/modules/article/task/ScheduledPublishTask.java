package org.example.cmscontent.modules.article.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.utils.RedisLockHelper;
import org.example.cmscontent.modules.article.service.ArticleService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 定时发布任务 —— 扫描到期的定时文章并自动发布。
 *
 * <h3>设计</h3>
 * <p>
 * 设计为轻量独立类，未来迁移到 Quartz 时只需：
 * </p>
 * <ol>
 *   <li>将本类继承 {@code QuartzJobBean}</li>
 *   <li>重写 {@code executeInternal} 调用 {@link #publishScheduledArticles()}</li>
 *   <li>添加 Quartz 的 {@code JobDetail} + {@code Trigger} 配置</li>
 * </ol>
 * <p>无需改动核心发布逻辑。</p>
 *
 * <h3>多实例安全（阶段 2）</h3>
 * <p>
 * {@code @Scheduled} 是<b>每个实例各自触发</b>的，N 个实例就是 N 倍执行。
 * 用 Redis 分布式锁把它变成"全站只有一个实例在跑"：
 * </p>
 * <pre>
 * 抢锁 lock:task:publish-scheduled:content（TTL 5 分钟；:content 后缀与主站隔离）
 *   成功 → 执行发布 → finally 释放锁
 *   失败 → 本实例跳过这一轮，什么都不做
 * </pre>
 * <p>
 * 为什么 TTL 给 5 分钟而不是 30 秒：TTL 必须明显大于"一次扫描的最长耗时"。
 * 若 TTL 比任务还短，锁会在任务跑完前过期，另一个实例就能进来 —— 锁形同虚设。
 * </p>
 * <p>
 * 诚实说明：这个任务本身是幂等的（只把 status=0 改成 1，值相同）。
 * 所以即使并发也不会写坏数据，加锁的价值是<b>省掉重复扫描和重复 update</b>，
 * 并为将来出现的非幂等任务打底。
 * </p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "cms.content.scheduled-publish.enabled", havingValue = "true")
@RequiredArgsConstructor
public class ScheduledPublishTask {

    /** 锁的 key：内容域专用（加 :content 后缀与主站区分；3G 后主站停用） */
    private static final String LOCK_KEY = "lock:task:publish-scheduled:content";

    /** 锁的存活时间：明显大于一次扫描的最长耗时（一次扫描通常 &lt; 1 秒） */
    private static final Duration LOCK_TTL = Duration.ofMinutes(5);

    private final ArticleService articleService;
    private final RedisLockHelper lockHelper;

    /**
     * 每 30 秒扫描一次，将到期的定时文章从草稿（status=0）改为已发布（status=1）。
     * <p>
     * 查询条件：status=0 AND scheduled_publish_time IS NOT NULL AND scheduled_publish_time &lt;= NOW()
     * 只更新 status 和 publish_time，不触发 AI 摘要/审核（这些在用户初次保存时已异步调用）。
     * </p>
     */
    @Scheduled(fixedDelay = 30_000, initialDelay = 15_000)
    public void publishScheduledArticles() {
        boolean executed = lockHelper.runWithLock(LOCK_KEY, LOCK_TTL, () -> {
            // 查询条件 + 状态变更都收进文章域，定时任务只负责触发
            int published = articleService.publishDueScheduledArticles();
            if (published > 0) {
                log.info("定时发布完成: {} 篇", published);
            }
        });
        if (!executed) {
            // 不是错误：说明另一个实例正在干活，本轮跳过
            log.debug("未抢到定时发布锁，本实例跳过本轮");
        }
    }
}
