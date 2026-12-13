package org.example.cmsadmin.common.aspect;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.example.cmsadmin.common.annotation.RateLimit;
import org.example.cmsadmin.common.config.RateLimitOverride;
import org.example.cmsadmin.common.config.RateLimitProperties;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.utils.RedisRateLimiter;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 限流切面 —— 按「客户端 IP + 接口」维度限流（阶段 2：改为 Redis 令牌桶）
 *
 * <h3>阶段 2 改了什么，为什么</h3>
 * <p>
 * 改前令牌桶存在 {@code ConcurrentHashMap<String, Bucket>} 里，<b>每个实例各一份</b>：
 * 2 个实例 = 2 倍额度，限流形同虚设。实测过：实例B 被限流拒绝后，实例A 同 IP 同接口仍放行。
 * </p>
 * <p>
 * 现在令牌桶存在 Redis（{@link RedisRateLimiter}，一段 Lua 脚本），所有实例共享同一个桶。
 * 限流语义（容量 + 贪心补充）与原 Bucket4j 配置一一对应，注解参数不用改。
 * </p>
 *
 * <h3>限流逻辑</h3>
 * <ol>
 *   <li>取客户端真实 IP（X-Forwarded-For → Proxy-Client-IP → RemoteAddr）</li>
 *   <li>用 {@code ratelimit:<IP>:<方法全限定名>} 作为桶的 key</li>
 *   <li>尝试取 1 个令牌：成功放行，失败抛 BusinessException</li>
 * </ol>
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class RateLimitAspect {

    private final RedisRateLimiter rateLimiter;
    private final RateLimitProperties rateLimitProperties;

    /** 记录每个接口上一次实际生效的参数，避免每次请求都刷日志 */
    private final Map<String, String> lastEffective = new ConcurrentHashMap<>();

    /**
     * 切点：所有标注了 @RateLimit 注解的方法
     */
    @Pointcut("@annotation(org.example.cmsadmin.common.annotation.RateLimit)")
    public void rateLimitPointcut() {}

    /**
     * 环绕通知：在目标方法执行前检查令牌桶
     * <p>
     * 如果令牌不足，直接抛出 BusinessException，不执行目标方法。
     * 令牌充足则消耗 1 个令牌并放行。
     * </p>
     *
     * @param joinPoint 切点连接点
     * @return 目标方法的原始返回值
     * @throws Throwable 目标方法异常或限流异常
     */
    @Around("rateLimitPointcut()")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        RateLimit rateLimit = method.getAnnotation(RateLimit.class);
        if (rateLimit == null) {
            // 理论上不会发生（切点已按注解匹配），留着防御
            return joinPoint.proceed();
        }

        String ip = getClientIp();
        // 桶的 key：IP + 方法全限定名，保证不同接口各自独立计数
        String bucketKey = "ratelimit:" + ip + ":"
                + method.getDeclaringClass().getName() + "." + method.getName();

        // Stage 5.1: Nacos override first, then fall back to annotation defaults.
        String methodKey = method.getDeclaringClass().getSimpleName() + "-" + method.getName();
        ResolvedRateLimit resolved = resolve(methodKey, rateLimit);

        boolean allowed = rateLimiter.tryAcquire(bucketKey,
                resolved.capacity(), resolved.refillRate(), resolved.refillPeriod());

        if (!allowed) {
            log.warn("请求被限流: IP={}, method={}", ip, method.getName());
            throw new BusinessException("操作过于频繁，请稍后再试");
        }
        return joinPoint.proceed();
    }

    /**
     * 获取客户端真实 IP
     * <p>
     * 优先级：X-Forwarded-For → Proxy-Client-IP → WL-Proxy-Client-IP → RemoteAddr
     * 与项目中其他获取 IP 的逻辑保持一致
     * </p>
     *
     * @return 客户端 IP 地址
     */
    private String getClientIp() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return "unknown";
        }
        HttpServletRequest request = attributes.getRequest();

        // 优先从代理头获取真实 IP
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // X-Forwarded-For 可能包含多个 IP（格式：client, proxy1, proxy2），取第一个
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    /**
     * 计算实际生效的限流参数。
     *
     * <p>Nacos 的 override 只覆盖配置了的字段；字段为 null 或非正数时回退到
     * {@link RateLimit} 注解值。非法值只打 WARN，不让请求因配置错误直接失败。</p>
     *
     * @param methodKey ClassSimpleName-methodName
     * @param fallback  注解上的默认参数
     * @return 实际传给 RedisRateLimiter 的参数
     */
    private ResolvedRateLimit resolve(String methodKey, RateLimit fallback) {
        long capacity = fallback.capacity();
        long refillRate = fallback.refillRate();
        long refillPeriod = fallback.refillPeriod();

        RateLimitOverride override = rateLimitProperties.getOverrides().get(methodKey);
        if (override != null) {
            capacity = pickPositive(override.capacity(), capacity, methodKey, "capacity");
            refillRate = pickPositive(override.refillRate(), refillRate, methodKey, "refill-rate");
            refillPeriod = pickPositive(override.refillPeriod(), refillPeriod, methodKey, "refill-period");
        }

        // 只在“实际生效值”变化时打日志；Nacos 刷新/服务启动时各打印一次
        String effective = capacity + "/" + refillRate + "/" + refillPeriod;
        String previous = lastEffective.put(methodKey, effective);
        if (!effective.equals(previous)) {
            log.info("限流参数生效: method={}, capacity={}, refillRate={}, refillPeriod={}s",
                    methodKey, capacity, refillRate, refillPeriod);
        }
        return new ResolvedRateLimit(capacity, refillRate, refillPeriod);
    }

    /**
     * 取 override 中的正整数值；null 或非正数回退默认值。
     */
    private long pickPositive(Long value, long fallback, String methodKey, String field) {
        if (value == null) {
            return fallback;
        }
        if (value > 0) {
            return value;
        }
        log.warn("限流 override 非法（{} 必须 > 0），回退注解默认值: method={}, value={}",
                field, methodKey, value);
        return fallback;
    }

    /**
     * 实际生效的限流参数。
     */
    private record ResolvedRateLimit(long capacity, long refillRate, long refillPeriod) {
    }
}
