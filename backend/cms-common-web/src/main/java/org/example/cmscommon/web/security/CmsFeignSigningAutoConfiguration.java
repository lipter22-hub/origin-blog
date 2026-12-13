package org.example.cmscommon.web.security;

import feign.RequestInterceptor;
import org.example.cmsadmin.common.web.InternalSignature;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.util.StringUtils;

import java.util.UUID;

/**
 * 服务间 Feign 调用自动签名（Step 2b-5：从主站下沉为公共能力）
 *
 * <h3>为什么需要它</h3>
 * <p>
 * 链路：浏览器 → 网关（签名）→ 服务A（验签）→【本拦截器签名】→ 服务B（验签）。
 * 进程间 Feign 调用如果不带签名，服务B 会按"请求签名缺失"拒绝。
 * </p>
 *
 * <h3>为什么下沉到 cms-common-web</h3>
 * <p>
 * 原来只在主站里有一份（`org.example.cmsadmin.config.FeignSigningConfig`）。
 * 内容/交互/用户服务以后都要互相 Feign 调用，复制多份会造成"每个服务一份签名逻辑"。
 * 抽成自动装配后：**只要服务引入了 cms-common-web + openfeign，就自动获得签名能力**，
 * 密钥统一从 `cms.security.internal-signing.secret` 读（环境变量 INTERNAL_SIGNING_SECRET）。
 * </p>
 *
 * <h3>签名内容必须与服务端一致</h3>
 * <p>
 * 服务端用 `request.getMethod()` + `request.getRequestURI()` + 原始 query string 验签。
 * 这里用 Feign 模板的 `method()` / `path()`（不含 host/query），query 从 `url()` 里截取，
 * 与 {@link InternalSignature#canonical} 的约定完全对应。
 * </p>
 */
@AutoConfiguration
@ConditionalOnClass(RequestInterceptor.class)
@ConditionalOnProperty(prefix = "cms.security.internal-signing", name = "enabled",
        havingValue = "true", matchIfMissing = true)
public class CmsFeignSigningAutoConfiguration {

    /**
     * 给所有 Feign 请求加一次性签名头
     *
     * @param secret 与所有服务共享的签名密钥（环境变量 INTERNAL_SIGNING_SECRET）
     * @return Feign 请求拦截器
     */
    @Bean
    public RequestInterceptor internalSignatureInterceptor(
            @Value("${cms.security.internal-signing.secret:}") String secret) {
        if (!StringUtils.hasText(secret)) {
            throw new IllegalStateException(
                    "cms.security.internal-signing.secret 未配置：服务间 Feign 调用需要内部签名"
                            + "（应从环境变量 INTERNAL_SIGNING_SECRET 注入）");
        }
        if (secret.length() < 32) {
            throw new IllegalStateException(
                    "cms.security.internal-signing.secret 太短（至少 32 字符）：Feign 签名密钥强度不足");
        }
        return template -> {
            long timestamp = System.currentTimeMillis() / 1000;
            String nonce = UUID.randomUUID().toString();
            String url = template.url();
            int queryStart = url.indexOf('?');
            String query = queryStart >= 0 ? url.substring(queryStart + 1) : "";
            String signature = InternalSignature.sign(
                    secret, template.method(), template.path(), query, timestamp, nonce);
            template.header(InternalSignature.HEADER_TS, String.valueOf(timestamp));
            template.header(InternalSignature.HEADER_NONCE, nonce);
            template.header(InternalSignature.HEADER_SIGNATURE, signature);
        };
    }
}
