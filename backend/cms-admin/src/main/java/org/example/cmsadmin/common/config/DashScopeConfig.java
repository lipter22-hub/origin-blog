package org.example.cmsadmin.common.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring AI Alibaba DashScope 配置
 * <p>
 * 注册 ChatClient Bean 并注入 CmsTools 作为默认工具集。
 * ChatClient 替代原有的手动 RestTemplate 调用，由框架自动处理
 * 请求构建、Function Calling 循环、响应解析。
 * </p>
 */
@Configuration
public class DashScopeConfig {

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder) {
        return builder.build();
    }
}
