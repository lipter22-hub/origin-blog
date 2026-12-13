package org.example.cmscommon.web.security;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * 服务安全配置（Step 0.5：令牌升级为签名）
 *
 * <h3>两个独立开关，不要混淆</h3>
 * <pre>
 *   cms.security.mode                     ：身份来源（jwt = 自己解析 JWT / header = 信任网关注入）
 *   cms.security.internal-signing.*       ：内网调用凭证（HMAC 短时签名，替代静态令牌）
 * </pre>
 * <p>
 * 两者正交：网关（WebFlux）只做"签发"，不校验；业务服务通常两个都开；
 * 纯内部服务（如 ai-service）只需要开签名校验、不需要身份还原。
 * </p>
 *
 * <h3>fail-safe</h3>
 * <p>
 * 声明了 {@code internal-signing.enabled=true} 但密钥为空时，过滤器构造直接抛异常 →
 * 服务启动失败。宁可起不来，也不要"看起来有校验、实际谁都能进"。
 * </p>
 */
@Data
@ConfigurationProperties(prefix = "cms.security")
public class CmsSecurityProperties {

    /** 鉴权模式：jwt（默认，无网关时）/ header（网关上线后） */
    private String mode = "jwt";

    /** 内网调用签名配置 */
    private InternalSigning internalSigning = new InternalSigning();

    /** 是否是"信任网关注入身份"的模式 */
    public boolean isHeaderMode() {
        return "header".equalsIgnoreCase(mode);
    }

    /**
     * 内网调用签名配置（网关签 → 下游验）
     */
    @Data
    public static class InternalSigning {

        /**
         * 是否启用签名校验。
         * <p>开启后密钥必填（空 → 启动失败）。</p>
         */
        private boolean enabled = false;

        /**
         * 网关与所有服务共享的密钥（≥32 字节随机串）。
         * <p>⚠️ 不能进 git；通过环境变量 {@code INTERNAL_SIGNING_SECRET} 注入。</p>
         */
        private String secret;

        /** 允许的时钟偏差（秒）：跨机器时钟可能有几秒误差 */
        private long clockSkewSeconds = 60;

        /** 允许不做签名校验的路径（探活 / 指标 / 错误页） */
        private List<String> whitelist = List.of("/actuator/**", "/error");
    }
}
