package org.example.cmsadmin.common.resilience;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.example.cmsadmin.common.config.CmsResilienceProperties;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.exception.RemoteServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 程序化熔断执行器单测（阶段 5.2）。
 *
 * <p>覆盖：AI 全异常降级、内容读只有 RemoteServiceException 降级、业务异常透传、enabled=false 直连。</p>
 */
class ResilienceExecutorTest {

    private CmsResilienceProperties properties;
    private ResilienceExecutor executor;

    @BeforeEach
    void setUp() {
        properties = new CmsResilienceProperties();
        CmsResilienceProperties.Instance ai = new CmsResilienceProperties.Instance();
        ai.setMinimumNumberOfCalls(2);
        ai.setWaitDurationInOpenState(Duration.ofMillis(200));
        properties.setAi(ai);
        CmsResilienceProperties.Instance content = new CmsResilienceProperties.Instance();
        content.setMinimumNumberOfCalls(2);
        content.setWaitDurationInOpenState(Duration.ofMillis(200));
        properties.setContentRead(content);
        executor = new ResilienceExecutor(CircuitBreakerRegistry.ofDefaults(), properties);
    }

    @Test
    @DisplayName("AI 调用失败：走降级")
    void aiFailureFallback() {
        String result = executor.executeAi(
                () -> {
                    throw new IllegalStateException("ai-service down");
                },
                t -> "fallback");
        assertEquals("fallback", result);
    }

    @Test
    @DisplayName("内容读下游不可用：走降级")
    void contentRemoteFailureFallback() {
        List<String> result = executor.executeContentRead(
                () -> {
                    throw new RemoteServiceException("内容服务暂时不可用");
                },
                Collections::emptyList);
        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("内容读业务异常：原样抛出，不降级")
    void contentBusinessErrorNotFallback() {
        BusinessException ex = assertThrows(BusinessException.class, () ->
                executor.executeContentRead(
                        () -> {
                            throw new BusinessException("文章不存在");
                        },
                        Collections::emptyList));
        assertEquals("文章不存在", ex.getMessage());
    }

    @Test
    @DisplayName("enabled=false：直接调用，不降级（A/B 开关）")
    void disabledBypassesFallback() {
        properties.getAi().setEnabled(false);
        assertThrows(IllegalStateException.class, () ->
                executor.executeAi(
                        () -> {
                            throw new IllegalStateException("should propagate when disabled");
                        },
                        t -> "fallback"));
    }
}
