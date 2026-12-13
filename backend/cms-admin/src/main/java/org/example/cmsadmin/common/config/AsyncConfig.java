package org.example.cmsadmin.common.config;


import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
public class AsyncConfig implements AsyncConfigurer {

    @Override
    public Executor getAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("log-async-");
        executor.initialize();
        return executor;
    }


    /**
     * Elasticsearch 全量重建索引专用线程池。
     * <p>
     * 为什么 ES 重建要单独一个池：它与 RAG 重建操作的是两套独立存储
     * （ES 索引 / Milvus 向量库），共用单线程池会出现"RAG 重建卡住 → ES 重建排不进队"。
     * 分开之后互不影响，出问题也好定位。
     * </p>
     *
     * @return 单线程的 ES 重建执行器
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
