package org.example.cmsai.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * RAG 全量重建的专用线程池
 *
 * <h3>为什么单独一个池、容量还是要 1</h3>
 * <p>
 * 重建是分钟级任务（逐篇调 embedding），丢进公共线程池会挤占别的异步任务。
 * 容量 1 是双保险：即使分布式锁出问题，本实例内部也不会并发跑两次重建。
 * </p>
 * <p>
 * 为什么这个池跟着 ai-service 走：重建是 AI 能力的一部分，
 * 池也属于它的运行时资源 —— 主站不再需要知道"重建用哪个线程池"。
 * </p>
 */
@Configuration
public class RagExecutorConfig {

    /**
     * 重建专用执行器
     *
     * @return 单线程执行器（线程名前缀 rag-reindex-，便于日志排查）
     */
    @Bean("ragReindexExecutor")
    public Executor ragReindexExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(4);
        executor.setThreadNamePrefix("rag-reindex-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        return executor;
    }
}
