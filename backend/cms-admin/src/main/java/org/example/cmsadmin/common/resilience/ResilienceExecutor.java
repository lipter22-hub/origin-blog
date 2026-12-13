package org.example.cmsadmin.common.resilience;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.config.CmsResilienceProperties;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.exception.RemoteServiceException;
import org.springframework.stereotype.Component;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 程序化熔断执行器（阶段 5.2）。
 *
 * <p>统一从 {@link CircuitBreakerRegistry} 取断路器，阈值来自 {@link CmsResilienceProperties}；
 * {@code enabled=false} 时直接执行，A/B 切换不重启（Nacos 刷新后立即生效）。
 * 这样既不用注释切面，也不用"minimum-calls=1000"之类的假关闭。</p>
 *
 * <h3>两类下游的语义差异</h3>
 * <ul>
 *   <li><b>AI</b>：任何异常（网络/超时/业务失败）都走降级文案，保持 3.6 的行为</li>
 *   <li><b>内容域读</b>：只有 {@link RemoteServiceException}（连接/超时/无响应）触发降级；
 *       内容域自己返回的业务错误（文章不存在等）原样抛出，不会被误判成熔断失败</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ResilienceExecutor {

    private final CircuitBreakerRegistry registry;
    private final CmsResilienceProperties properties;

    /**
     * 执行 AI 调用：任何异常都降级
     *
     * @param action   实际调用
     * @param fallback 降级逻辑（参数为原始异常）
     * @param <T>      返回类型
     * @return 调用结果或降级结果
     */
    public <T> T executeAi(Supplier<T> action, Function<Throwable, T> fallback) {
        return execute("ai", action, fallback, true, false);
    }

    /**
     * 执行内容域读调用：只有下游不可用才降级，业务错误原样抛出
     *
     * @param action   实际调用
     * @param fallback 降级逻辑
     * @param <T>      返回类型
     * @return 调用结果或降级结果
     */
    public <T> T executeContentRead(Supplier<T> action, Supplier<T> fallback) {
        return execute("content-read", action, t -> fallback.get(), false, true);
    }

    /**
     * 通用执行
     *
     * @param target       目标名（同时作为 CircuitBreaker 名称与配置分组）
     * @param action       实际调用
     * @param fallback     降级逻辑
     * @param fallbackAll  是否任何异常都降级（true=AI；false=内容读）
     * @param ignoreBiz    是否忽略业务异常（内容读为 true）
     * @param <T>          返回类型
     * @return 结果
     */
    private <T> T execute(String target, Supplier<T> action, Function<Throwable, T> fallback,
                          boolean fallbackAll, boolean ignoreBiz) {
        CmsResilienceProperties.Instance cfg = properties.byTarget(target);
        if (cfg == null || !cfg.isEnabled()) {
            return action.get();
        }

        CircuitBreaker breaker = registry.circuitBreaker(target,
                () -> buildConfig(cfg, ignoreBiz));

        try {
            return breaker.executeSupplier(action);
        } catch (CallNotPermittedException e) {
            // 熔断打开：直接降级，不再发起真实调用
            log.warn("熔断打开，直接降级: target={}, state={}", target, breaker.getState());
            return fallback.apply(e);
        } catch (RuntimeException e) {
            if (fallbackAll) {
                return fallback.apply(e);
            }
            if (e instanceof RemoteServiceException) {
                return fallback.apply(e);
            }
            // 内容域业务错误：原样抛给上层，不计入失败率（recordException 已限制只记录 Remote）
            if (e instanceof BusinessException) {
                throw e;
            }
            throw e;
        }
    }

    /**
     * 构建 CircuitBreakerConfig
     *
     * @param cfg       配置
     * @param ignoreBiz 是否只把 RemoteServiceException 计为失败
     * @return Resilience4j 配置
     */
    private CircuitBreakerConfig buildConfig(CmsResilienceProperties.Instance cfg, boolean ignoreBiz) {
        CircuitBreakerConfig.Builder builder = CircuitBreakerConfig.custom()
                .slidingWindowSize(cfg.getSlidingWindowSize())
                .minimumNumberOfCalls(cfg.getMinimumNumberOfCalls())
                .failureRateThreshold(cfg.getFailureRateThreshold())
                .waitDurationInOpenState(cfg.getWaitDurationInOpenState())
                .permittedNumberOfCallsInHalfOpenState(cfg.getPermittedNumberOfCallsInHalfOpenState())
                .automaticTransitionFromOpenToHalfOpenEnabled(
                        cfg.isAutomaticTransitionFromOpenToHalfOpenEnabled());
        if (ignoreBiz) {
            // 只有连接失败/超时/无响应才计入熔断失败；业务异常不计
            builder.recordException(t -> t instanceof RemoteServiceException);
        }
        return builder.build();
    }
}
