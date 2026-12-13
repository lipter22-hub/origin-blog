package org.example.cmsuser.modules.accesslog.service;

import org.example.cmsuser.modules.accesslog.entity.AccessLog;

/**
 * 访问日志服务（PV/UV 统计数据源）。
 */
public interface AccessLogService {

    /**
     * 异步保存访问日志实体
     *
     * @param accessLog 访问日志
     */
    void saveAsync(AccessLog accessLog);

    /**
     * 记录文章访问（旁路异步，失败不影响主流程）。
     *
     * <p>3G 后公开文章详情由内容域提供、请求仍经过主站 BFF，
     * 因此由 BFF 在详情接口调用本方法记录访问；原来的
     * {@code ArticleAccessInterceptor}（只拦 /article/**）已随 3G 删除。</p>
     *
     * @param articleId 文章 ID
     * @param userId    登录用户 ID（匿名访问为 null）
     * @param pageUrl   页面 URL
     * @param ip        客户端 IP
     * @param referer   来源页
     * @param userAgent User-Agent
     */
    void saveArticleAccess(Long articleId, Long userId, String pageUrl,
                           String ip, String referer, String userAgent);
}
