package org.example.cmscontent.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * 异步执行器配置（Step 3：随内容域从主站迁移）
 *
 * <h3>两类线程池</h3>
 * <ul>
 *   <li>默认 {@code @Async} 执行器：文章搜索索引（ArticleSearchService.index/delete）等轻任务</li>
 *   <li>{@code esIndexExecutor}：ES 全量重建专用单线程池，与其它异步任务隔离，
 *       避免"重建卡住 → 其它异步任务排队"</li>
 * </ul>
 */
@Configuration
public class ContentAsyncConfig implements AsyncConfigurer {

    /**
     * 默认异步执行器
     *
     * @return 线程池
     */
    @Override
    public Executor getAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("content-async-");
        executor.initialize();
        return executor;
    }

    /**
     * ES 索引重建专用线程池（单线程，互不干扰）
     *
     * @return 线程池
     */
    @Bean("esIndexExecutor")
    public Executor esIndexExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(1);
        executor.setThreadNamePrefix("es-reindex-");
        executor.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
        return executor;
    }
}
