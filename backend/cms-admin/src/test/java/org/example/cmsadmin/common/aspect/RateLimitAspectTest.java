package org.example.cmsadmin.common.aspect;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.example.cmsadmin.common.annotation.RateLimit;
import org.example.cmsadmin.common.config.RateLimitOverride;
import org.example.cmsadmin.common.config.RateLimitProperties;
import org.example.cmsadmin.common.utils.RedisRateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 限流 override 单测（阶段 5.1）：覆盖命中、未命中回退注解、非法值回退三条路径。
 */
class RateLimitAspectTest {

    private RedisRateLimiter rateLimiter;
    private RateLimitProperties properties;
    private RateLimitAspect aspect;

    @BeforeEach
    void setUp() {
        rateLimiter = mock(RedisRateLimiter.class);
        properties = new RateLimitProperties();
        aspect = new RateLimitAspect(rateLimiter, properties);
        when(rateLimiter.tryAcquire(anyString(), anyLong(), anyLong(), anyLong())).thenReturn(true);
    }

    @Test
    @DisplayName("存在 override：使用 Nacos 下发的参数")
    void usesOverrideWhenPresent() throws Throwable {
        properties.getOverrides().put("Dummy-limited", new RateLimitOverride(2L, 1L, 60L));

        invoke(Dummy.class.getMethod("limited"));

        verify(rateLimiter).tryAcquire(startsWith("ratelimit:"), eq(2L), eq(1L), eq(60L));
    }

    @Test
    @DisplayName("没有 override：回退注解默认值")
    void fallsBackToAnnotationWhenAbsent() throws Throwable {
        invoke(Dummy.class.getMethod("limited"));

        verify(rateLimiter).tryAcquire(startsWith("ratelimit:"), eq(10L), eq(5L), eq(60L));
    }

    @Test
    @DisplayName("override 非法：逐字段回退注解默认值")
    void fallsBackWhenOverrideInvalid() throws Throwable {
        properties.getOverrides().put("Dummy-limited", new RateLimitOverride(0L, -1L, null));

        invoke(Dummy.class.getMethod("limited"));

        verify(rateLimiter).tryAcquire(startsWith("ratelimit:"), eq(10L), eq(5L), eq(60L));
    }

    private Object invoke(Method method) throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        MethodSignature signature = mock(MethodSignature.class);
        when(joinPoint.getSignature()).thenReturn(signature);
        when(signature.getMethod()).thenReturn(method);
        when(joinPoint.proceed()).thenReturn("ok");

        Object result = aspect.around(joinPoint);
        assertEquals("ok", result);
        return result;
    }

    /**
     * 测试用限流方法，参数与真实 Controller 一致。
     */
    static class Dummy {

        @RateLimit(capacity = 10, refillRate = 5, refillPeriod = 60)
        public String limited() {
            return "ok";
        }
    }
}
