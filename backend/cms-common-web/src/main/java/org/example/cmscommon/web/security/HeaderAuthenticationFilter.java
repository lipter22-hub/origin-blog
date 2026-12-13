package org.example.cmscommon.web.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 把网关注入的身份 header 还原成 Spring Security 认证（阶段 3.3 / D2）
 *
 * <h3>为什么必须挂在 Security 链内部</h3>
 * <p>
 * Spring Security 的授权判断发生在 {@code FilterChainProxy} 内部（顺序固定为 -100）。
 * 如果这个过滤器由 Boot 自动注册到 Servlet 容器（默认顺序最低），它会跑在
 * <b>整个 Security 链之后</b>——授权时看不到身份，{@code @PreAuthorize} 会 403。
 * 所以它只能通过各服务的 {@code SecurityConfig} 用
 * {@code addFilterBefore(..., UsernamePasswordAuthenticationFilter.class)} 插进链里。
 * </p>
 *
 * <h3>为什么先 clearContext</h3>
 * <p>
 * 容器线程是复用的。上一个请求如果没清理干净（例如异常路径），下一个请求可能"继承"
 * 别人的身份——这就是串号。先清空再按 header 设置，最稳。
 * </p>
 *
 * <h3>没有身份时怎么办</h3>
 * <p>
 * 什么都不做（保持匿名），交给 Security 的授权规则决定是放行（/public/**）还是 401。
 * 这里绝不抛异常，否则匿名用户连公开接口都打不开。
 * </p>
 */
@Slf4j
@RequiredArgsConstructor
public class HeaderAuthenticationFilter extends OncePerRequestFilter {

    private final HeaderUserPrincipalFactory principalFactory;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        // 防止线程复用导致的身份残留
        SecurityContextHolder.clearContext();

        UserPrincipal principal = principalFactory.fromRequest(request);
        if (principal != null) {
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    principal, null, principal.getAuthorities());
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }

        filterChain.doFilter(request, response);
    }
}
