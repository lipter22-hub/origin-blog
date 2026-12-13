package org.example.cmsit;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * 链路 2：gateway → admin BFF → ai-service（AI 问答）。
 *
 * <p>验证 AI 依赖链：网关 → BFF → AI Gateway → ai-service。
 * 需要真实模型调用，因此只在按需集成测试（-Dcms.it.enabled=true）时运行。</p>
 */
@EnabledIfSystemProperty(named = "cms.it.enabled", matches = "true")
class AiAssistantSmokeTest {

    /**
     * AI 问答应返回 200 + 非空 answer
     *
     * @throws Exception 请求失败
     */
    @Test
    @DisplayName("AI 问答：gateway → BFF → ai-service")
    void aiAsk() throws Exception {
        JsonNode root = IntegrationTestSupport.postJson("/public/ai/ask",
                Map.of("question", "用一句话介绍 Spring Boot"));

        assertEquals(200, root.path("code").asInt(), "业务 code 应为 200");
        String answer = root.path("data").path("answer").asText("");
        assertFalse(answer.isBlank(), "AI answer 不应为空");
    }
}
