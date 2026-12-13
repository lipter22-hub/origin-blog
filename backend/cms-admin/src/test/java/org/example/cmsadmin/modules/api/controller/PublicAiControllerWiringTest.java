package org.example.cmsadmin.modules.api.controller;

import org.example.cmsadmin.modules.ai.service.AiWritingService;
import org.example.cmsadmin.modules.api.client.AiClient;
import org.example.cmsadmin.modules.api.client.AiGateway;
import org.example.cmsadmin.integration.content.ContentGateway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;

/**
 * PublicAiController 装配测试 —— 不依赖数据库 / Milvus / 大模型，只验证 Spring 能不能把它装配起来。
 *
 * <h3>阶段 3.4 之后这个测试变了什么</h3>
 * <p>
 * 控制器原来直接依赖 {@code RagService} 和一个 {@code @Qualifier("ragIndexExecutor")} 线程池。
 * 现在 RAG 能力（连同线程池）整体搬到 ai-service，主站只依赖 {@link AiClient}（Feign 客户端），
 * 所以：
 * </p>
 * <ul>
 *   <li>stub 里把 {@code RagService} 换成 {@code AiClient}</li>
 *   <li>原来"线程池容量必须为 1"的两个断言<b>迁移到 ai-service</b>（本测试不再负责）</li>
 * </ul>
 * <p>
 * 保留这个测试的价值：构造器注入的依赖一旦少一个 / 多一个，这里立刻红，
 * 而不是等到启动时才报 {@code NoSuchBeanDefinitionException}。
 * </p>
 */
class PublicAiControllerWiringTest {

    /**
     * 控制器需要的三个依赖，全部用 mock 代替真实实现
     */
    @TestConfiguration
    static class StubDeps {

        @Bean
        AiWritingService aiWritingService() {
            return mock(AiWritingService.class);
        }

        @Bean
        AiClient aiClient() {
            return mock(AiClient.class);
        }

        /** 阶段 3.6：问答/相似/索引改走带熔断的网关 */
        @Bean
        AiGateway aiGateway() {
            return mock(AiGateway.class);
        }

        /** 3F-3：控制器改为走内容域适配层 */
        @Bean
        ContentGateway contentGateway() {
            return mock(ContentGateway.class);
        }
    }

    @Test
    @DisplayName("控制器能从容器装配出来（AI 调用由 AiGateway 提供熔断，重建任务仍用 AiClient）")
    void controllerWiresWithAiClient() {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext()) {
            ctx.register(StubDeps.class, PublicAiController.class);
            ctx.refresh();

            PublicAiController controller = ctx.getBean(PublicAiController.class);
            assertNotNull(controller, "控制器必须能装配成功，构造器参数对不上这里就会失败");
            assertNotNull(ctx.getBean(AiGateway.class), "AiGateway 必须由容器提供");
            assertNotNull(ctx.getBean(AiClient.class), "AiClient 必须由容器提供（重建任务用）");
        }
    }

    // ==================== SSE 分帧（顺带放在同一个类里，共用断言工具） ====================

    @Test
    @DisplayName("toSseFrame 是包级可见的纯函数，可独立验证")
    void sseFrameIsTestable() {
        Map<String, String> cases = Map.of(
                "单行", "你好",
                "多行", "a\nb",
                "CRLF", "a\r\nb");
        assertEquals("data:你好\n\n", PublicAiController.toSseFrame(cases.get("单行")));
        assertEquals("data:a\ndata:b\n\n", PublicAiController.toSseFrame(cases.get("多行")));
        assertEquals("data:a\ndata:b\n\n", PublicAiController.toSseFrame(cases.get("CRLF")));
    }
}
