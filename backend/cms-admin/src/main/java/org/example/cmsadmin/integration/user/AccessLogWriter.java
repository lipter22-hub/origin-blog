package org.example.cmsadmin.integration.user;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * 访问日志异步写入器（阶段 4.4-B）。
 *
 * <p>PV 统计是旁路能力：用独立线程 + 吞异常调用 user-service，
 * 保证文章详情接口不被访问日志拖慢、也不会因日志失败而报错。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccessLogWriter {

    private final UserDomainGateway userDomainGateway;

    /**
     * 异步记录文章访问
     *
     * @param articleId 文章 ID
     * @param userId    登录用户 ID（匿名 null）
     * @param pageUrl   页面 URL
     * @param ip        客户端 IP
     * @param referer   来源页
     * @param userAgent User-Agent
     */
    @Async
    public void saveArticleAccess(Long articleId, Long userId, String pageUrl,
                                  String ip, String referer, String userAgent) {
        try {
            userDomainGateway.saveArticleAccess(articleId, userId, pageUrl, ip, referer, userAgent);
        } catch (Exception e) {
            log.warn("记录访问日志失败（不影响主流程）: articleId={}, err={}", articleId, e.getMessage());
        }
    }
}
