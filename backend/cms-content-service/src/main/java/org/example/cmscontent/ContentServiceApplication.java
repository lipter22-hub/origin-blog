package org.example.cmscontent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 内容域服务启动类（阶段 4.2）
 *
 * <p>
 * 负责文章 / 分类 / 标签 / 专栏 / 单页 / 附件 / 内容统计。边界与标准见
 * {@code docs/阶段4.2-content-service切割方案.md} 与 {@code docs/微服务标准约定.md}。
 * </p>
 *
 * <p>
 * 需要 {@code @EnableAsync}（ES 异步索引）、{@code @EnableCaching}（文章详情缓存）
 * </p>
 */
@SpringBootApplication
@EnableFeignClients(basePackages = "org.example.cmscontent.client")
@EnableAsync
@EnableCaching
@EnableScheduling
public class ContentServiceApplication {

    /**
     * @param args 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(ContentServiceApplication.class, args);
    }
}
