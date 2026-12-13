package org.example.cmsit;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 链路 1：gateway → admin BFF → content-service（公开文章列表）。
 *
 * <p>验证跨服务的读链路：网关路由 → BFF 聚合 → 内容域 Feign。</p>
 */
@EnabledIfSystemProperty(named = "cms.it.enabled", matches = "true")
class ArticleListSmokeTest {

    /**
     * 公开文章列表应返回 200 + 非空 records
     *
     * @throws Exception 请求失败
     */
    @Test
    @DisplayName("公开文章列表：gateway → BFF → content")
    void publicArticleList() throws Exception {
        JsonNode root = IntegrationTestSupport.getJson("/public/articles?page=1&size=1");

        assertEquals(200, root.path("code").asInt(), "业务 code 应为 200");
        JsonNode data = root.path("data");
        assertTrue(data.path("records").isArray(), "data.records 应为数组");
        assertTrue(data.path("records").size() > 0, "应至少返回一篇文章");
        assertTrue(data.path("total").asInt() > 0, "文章总数应大于 0");
    }
}
