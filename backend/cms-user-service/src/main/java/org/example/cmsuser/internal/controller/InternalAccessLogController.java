package org.example.cmsuser.internal.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsuser.modules.accesslog.service.AccessLogService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 内部访问日志接口（阶段 4.4-B，仅内网 HMAC 调用）。
 *
 * <p>PV/UV 数据源归 user-service；BFF 记录文章访问时异步调用本接口，
 * statistics 仍读同一张 cms_access_log，无需改统计模块。</p>
 */
@RestController
@RequestMapping("/internal/access-log")
@RequiredArgsConstructor
public class InternalAccessLogController {

    private final AccessLogService accessLogService;

    /**
     * 记录一次文章访问（异步落库）
     *
     * @param articleId 文章 ID
     * @param userId    登录用户 ID（匿名访问为 null）
     * @param pageUrl   页面 URL
     * @param ip        客户端 IP
     * @param referer   来源页
     * @param userAgent User-Agent
     * @return 成功结果
     */
    @PostMapping("/article")
    public Result<Void> saveArticleAccess(@RequestParam Long articleId,
                                          @RequestParam(required = false) Long userId,
                                          @RequestParam(required = false) String pageUrl,
                                          @RequestParam(required = false) String ip,
                                          @RequestParam(required = false) String referer,
                                          @RequestParam(required = false) String userAgent) {
        accessLogService.saveArticleAccess(articleId, userId, pageUrl, ip, referer, userAgent);
        return Result.success();
    }
}
