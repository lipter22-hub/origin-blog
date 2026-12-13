package org.example.cmsadmin.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 定时任务配置
 * <p>
 * 启用 Spring 内置定时任务支持，当前仅用于文章定时发布。
 * 未来如需分布式调度，可将任务逻辑迁移到 Quartz JobBean 并移除此配置。
 * </p>
 */
@Configuration
@EnableScheduling
public class ScheduledConfig {
}
