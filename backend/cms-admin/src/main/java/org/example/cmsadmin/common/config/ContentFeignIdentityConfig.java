package org.example.cmsadmin.common.config;

import feign.RequestInterceptor;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 调用内容域的 Feign 身份透传（3F-2）
 *
 * <h3>为什么需要</h3>
 * <p>
 * 3F 之后 BFF 经 Feign 调内容域内部接口，但内容域的部分业务方法（点赞/收藏/公开详情里的
 * 已赞/已藏标记）内部读 {@code SecurityContext}。把登录态复制成 {@code X-User-*} 头，
 * 内容域的 {@code HeaderAuthenticationFilter} 会还原成同样的 {@link UserPrincipal}，
 * <b>业务实现无需为跨服务改签名</b>。
 * </p>
 *
 * <h3>为什么是全局拦截器</h3>
 * <p>
 * 局部 @FeignClient(configuration=...) 的配置类若被组件扫描会泄漏成全局 bean；
 * 而这里"有登录态就带、没有就不带"对所有下游都无害（内部接口只由签名保护）。
 * 系统调用线程（MQ 消费者等）没有 SecurityContext，不会带头，符合内容域系统接口的预期。
 * </p>
 */
@Configuration
public class ContentFeignIdentityConfig {

    /**
     * 身份头透传拦截器
     *
     * @return Feign 请求拦截器
     */
    @Bean
    public RequestInterceptor contentIdentityForwardingInterceptor() {
        return template -> {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal user)) {
                return;
            }
            putIfPresent(template, "X-User-Id", user.getId() == null ? null : String.valueOf(user.getId()));
            putIfPresent(template, "X-User-Role", user.getRole());
            // HTTP header 必须是 ISO-8859-1：中文昵称/用户名直接转发会被 Tomcat 400（CLAUDE 规则 49）
            putIfPresent(template, "X-User-Name", asciiOrNull(user.getUsername()));
            putIfPresent(template, "X-User-Nickname", asciiOrNull(user.getNickname()));
            putIfPresent(template, "X-User-Avatar", user.getAvatar());
            putIfPresent(template, "X-User-Role-Id",
                    user.getRoleId() == null ? null : String.valueOf(user.getRoleId()));
        };
    }

    /**
     * 只在有值时写入 header（空字符串会是非法头值）
     *
     * @param template 请求模板
     * @param name     头名
     * @param value    头值
     */
    /**
     * 非 ASCII 值返回 null（宁可少传，也不要把中文写进 header）
     *
     * @param value 原始值
     * @return ASCII 值或 null
     */
    private static String asciiOrNull(String value) {
        if (value == null) {
            return null;
        }
        for (int i = 0; i < value.length(); i++) {
            if (value.charAt(i) > 0x7F) {
                return null;
            }
        }
        return value;
    }

    private static void putIfPresent(feign.RequestTemplate template, String name, String value) {
        if (value != null && !value.isEmpty()) {
            template.header(name, value);
        }
    }
}
