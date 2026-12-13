package org.example.cmscontent.internal;

import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 内部接口的"当前用户"读取工具（3F-1）
 *
 * <h3>身份从哪来</h3>
 * <p>
 * admin BFF 通过 Feign 调内容域内部接口时，会由 admin 侧的 Feign 身份拦截器
 * 把登录态复制成 {@code X-User-*} 请求头；内容域的
 * {@code HeaderAuthenticationFilter} 再还原成 {@link UserPrincipal}。
 * 因此内部 controller 只需要和普通业务 controller 一样读 SecurityContext。
 * </p>
 *
 * <h3>系统调用没有身份</h3>
 * <p>
 * MQ 消费者线程（AI 审核/摘要写回）等系统调用不会带身份头。
 * 这些内部接口（updateAiRisk / updateAiSummary / ES 索引等）**不能调用本类**，
 * 它们本身也不依赖登录态；只有"用户主动操作"的接口才要求身份。
 * </p>
 */
public final class InternalUserSupport {

    private InternalUserSupport() {
        // 工具类
    }

    /**
     * 取当前用户（必须已登录）
     *
     * @return 登录用户
     * @throws BusinessException 未登录时
     */
    public static UserPrincipal requireUser() {
        UserPrincipal user = currentUserOrNull();
        if (user == null) {
            throw new BusinessException("请先登录");
        }
        return user;
    }

    /**
     * 取当前用户（可能未登录）
     *
     * @return 登录用户；未登录返回 null
     */
    public static UserPrincipal currentUserOrNull() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal user) {
            return user;
        }
        return null;
    }

    /**
     * 取当前用户 ID（必须已登录）
     *
     * @return 用户ID
     */
    public static Long requireUserId() {
        return requireUser().getId();
    }
}
