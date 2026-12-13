package org.example.cmsinteraction;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 交互域服务启动类（阶段 4.3）。
 *
 * <p>负责：评论 / 关注 / 通知 / 公告 / 举报 / 阅读历史。</p>
 *
 * <p>阶段进度：4.3-0 仅骨架（不接流量、不启消费者）；
 * 4.3-A 起搬迁交互域代码，4.3-C 切流。</p>
 *
 * <p>需要 {@code @EnableAsync}（通知异步发送/邮件）、{@code @EnableScheduling}
 * （outbox relay 定时投递）。</p>
 */
@SpringBootApplication
@EnableFeignClients(basePackages = "org.example.cmsinteraction.client")
@EnableAsync
@EnableScheduling
public class InteractionServiceApplication {

    /**
     * @param args 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(InteractionServiceApplication.class, args);
    }
}
