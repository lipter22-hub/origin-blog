package org.example.cmsai.config;

import org.example.cmscommon.web.security.InternalSignatureFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * 把内部签名校验过滤器装进 Servlet 容器（Step 0.5）
 *
 * <h3>为什么 ai-service 需要这个</h3>
 * <p>
 * ai-service 的 {@code /internal/ai/**} 是给主站调用的内部接口，原来只靠 "监听 127.0.0.1"
 * + 容器网络隔离来保护。一旦部署方式变化（监听 0.0.0.0 / 容器端口暴露），就是无鉴权的内部 API。
 * </p>
 * <p>
 * 所以这里复用 {@code cms-common-web} 的签名过滤器：主站 Feign 调用时签名，
 * 本服务校验通过才放行。
 * </p>
 *
 * <h3>为什么不用 Security 链</h3>
 * <p>
 * ai-service 没有 Spring Security（不需要用户体系），只有一个 Servlet 容器。
 * 直接注册为容器级 Filter 即可；顺序设为最高，保证在任何业务处理之前执行。
 * </p>
 *
 * <h3>为什么过滤器 Bean 是自动装配来的</h3>
 * <p>
 * {@code cms-common-web} 的自动装配已经根据
 * {@code cms.security.internal-signing.enabled=true} 创建了
 * {@link InternalSignatureFilter}（并禁用了它自己的容器注册，避免重复）。
 * 这里补一个"启用的"注册，只作用于本服务。
 * </p>
 */
@Configuration
public class InternalSigningFilterConfig {

    /**
     * 在 Servlet 容器层启用签名校验（最高优先级）
     *
     * @param filter 自动装配创建的签名过滤器
     * @return 已启用的注册信息
     */
    @Bean
    public FilterRegistrationBean<InternalSignatureFilter> internalSignatureFilterServletRegistration(
            InternalSignatureFilter filter) {
        FilterRegistrationBean<InternalSignatureFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(true);
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registration.addUrlPatterns("/*");
        return registration;
    }
}
