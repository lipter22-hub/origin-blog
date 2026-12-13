package org.example.cmsadmin;


import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * CMS 后台管理系统主启动类
 *
 * 开启异步支持（RabbitMQ 消费者）和 Spring Cache 缓存（Redis 实现）
 *
 */
@EnableFeignClients
@EnableAsync
@EnableCaching
@SpringBootApplication
public class CmsAdminApplication {

    public static void main(String[] args) {
        SpringApplication.run(CmsAdminApplication.class, args);
    }

}
