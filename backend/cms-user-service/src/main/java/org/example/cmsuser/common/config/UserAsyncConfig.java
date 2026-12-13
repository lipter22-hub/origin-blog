package org.example.cmsuser.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * 用户域异步线程池（阶段 4.4-B）。
 *
 * <p>日志/访问日志的写库走 @Async；不配置 AsyncConfigurer 时 Spring 会用
 * SimpleAsyncTaskExecutor（每次新建线程、无上限），并发高时可能打爆线程。这里显式配置有界线程池。</p>
 */
@Configuration
public class UserAsyncConfig implements AsyncConfigurer {

    @Override
    public Executor getAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(3);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("user-async-");
        executor.initialize();
        return executor;
    }
}