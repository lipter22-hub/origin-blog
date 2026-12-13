package org.example.cmscommon.web.security;

import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.web.NonceStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;

/**
 * 内网调用签名校验的自动装配（Step 0.5）
 *
 * <h3>它提供什么</h3>
 * <p>
 * 当 {@code cms.security.internal-signing.enabled=true} 时，注册
 * {@link InternalSignatureFilter}：校验每个请求的 {@code X-Internal-Ts / Nonce / Signature}。
 * 任何绕过网关直连服务端口的请求都会被 401。
 * </p>
 *
 * <h3>为什么和"身份还原"拆成两个自动配置</h3>
 * <p>
 * 网关模式下业务服务两者都要；但纯内部服务（如 ai-service）只需要校验"调用方确实是可信服务"，
 * 不需要从 header 还原用户身份。拆开后各服务按需开启。
 * </p>
 *
 * <h3>两个必须知道的坑</h3>
 * <ol>
 *   <li>本类必须登记在 {@code META-INF/spring/...AutoConfiguration.imports}，否则不会加载（且不报错）</li>
 *   <li>Filter Bean 会被 Boot 自动注册到 Servlet 容器（默认顺序最低、跑在 Security 之外），
 *       所以这里用 {@link FilterRegistrationBean#setEnabled(boolean) setEnabled(false)} 禁掉自动注册，
 *       由各服务的 {@code SecurityConfig} 显式插进 Security 链</li>
 * </ol>
 */
@Slf4j
@AutoConfiguration
@ConditionalOnProperty(name = "cms.security.internal-signing.enabled", havingValue = "true")
@EnableConfigurationProperties(CmsSecurityProperties.class)
public class CmsInternalSignatureAutoConfiguration {

    /**
     * 签名校验过滤器。
     * <p>nonce 存储优先用容器里的实现（common-redis 提供 {@code RedisNonceStore}，多实例共享）；
     * 没有就退回内存实现（单实例可用，文档已说明限制）。</p>
     *
     * @param properties  安全配置
     * @param nonceStores nonce 存储候选
     * @return 签名过滤器
     */
    @Bean
    @ConditionalOnMissingBean
    public InternalSignatureFilter internalSignatureFilter(CmsSecurityProperties properties,
                                                           ObjectProvider<NonceStore> nonceStores) {
        CmsSecurityProperties.InternalSigning cfg = properties.getInternalSigning();
        String[] whitelist = cfg.getWhitelist() == null ? new String[0]
                : cfg.getWhitelist().toArray(new String[0]);
        NonceStore store = nonceStores.getIfAvailable(InMemoryNonceStore::new);
        log.info("启用内网签名校验（时间窗 {}s，nonce 存储 {}）",
                cfg.getClockSkewSeconds(), store.getClass().getSimpleName());
        return new InternalSignatureFilter(cfg.getSecret(), cfg.getClockSkewSeconds(), whitelist, store);
    }

    /**
     * 禁止 Boot 把签名过滤器自动注册进 Servlet 容器（只允许它出现在 Security 链里）
     *
     * @param filter 过滤器
     * @return 已禁用自动注册的登记信息
     */
    @Bean
    public FilterRegistrationBean<InternalSignatureFilter> internalSignatureFilterRegistration(
            InternalSignatureFilter filter) {
        FilterRegistrationBean<InternalSignatureFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}
