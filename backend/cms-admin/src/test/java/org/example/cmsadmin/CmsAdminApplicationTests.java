package org.example.cmsadmin;

import org.example.cmscommon.outbox.OutboxWriter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

// P0-A：CI 里没有 MySQL / RabbitMQ / Nacos，也不能依赖 .env；
// 固定使用 test profile（H2 + 关闭 Nacos/Rabbit 监听）。这样同一份测试
// 在本地和 Gitee Go 上行为一致，不会因为本机有中间件而“假绿”。
@ActiveProfiles("test")
@SpringBootTest(properties = "spring.cloud.nacos.config.enabled=false")
class CmsAdminApplicationTests {

    /**
     * 测试关闭 outbox 自动配置后，EventPublisher 仍强依赖 OutboxWriter；
     * 用 mock 提供该 bean，避免为了一个上下文冒烟测试去启动 Rabbit/Redis。
     */
    @MockitoBean
    private OutboxWriter outboxWriter;

    @Test
    void contextLoads() {
    }

}
