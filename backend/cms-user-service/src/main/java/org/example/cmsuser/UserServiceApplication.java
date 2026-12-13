package org.example.cmsuser;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 用户域服务启动类（阶段 4.4）。
 *
 * <p>负责：用户 / 认证 / 角色 / 菜单 / 部门 / 审计 / 操作日志 / 访问日志。</p>
 *
 * <p>阶段进度：4.4-0 仅骨架（不接流量、不启消费者）；
 * 4.4-A 起迁移用户与认证代码，4.4-D 切流。</p>
 */
@SpringBootApplication
@EnableFeignClients(basePackages = "org.example.cmsuser")
@EnableAsync
@EnableScheduling
public class UserServiceApplication {

    /**
     * @param args 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(UserServiceApplication.class, args);
    }
}
