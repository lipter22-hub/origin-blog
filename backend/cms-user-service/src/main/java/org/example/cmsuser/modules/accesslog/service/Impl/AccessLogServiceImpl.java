package org.example.cmsuser.modules.accesslog.service.Impl;

import lombok.RequiredArgsConstructor;
import org.example.cmsuser.modules.accesslog.entity.AccessLog;
import org.example.cmsuser.modules.accesslog.mapper.AccessLogMapper;
import org.example.cmsuser.modules.accesslog.service.AccessLogService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 访问日志服务实现。
 */
@Service
@RequiredArgsConstructor
public class AccessLogServiceImpl implements AccessLogService {

    private final AccessLogMapper accessLogMapper;

    /**
     * {@inheritDoc}
     */
    @Async
    @Override
    public void saveAsync(AccessLog accessLog) {
        accessLogMapper.insert(accessLog);
    }

    /**
     * {@inheritDoc}
     */
    @Async
    @Override
    public void saveArticleAccess(Long articleId, Long userId, String pageUrl,
                                  String ip, String referer, String userAgent) {
        AccessLog accessLog = new AccessLog();
        accessLog.setArticleId(articleId);
        accessLog.setUserId(userId);
        accessLog.setPageUrl(pageUrl);
        accessLog.setIp(ip);
        accessLog.setReferer(referer);
        accessLog.setUserAgent(userAgent);
        accessLog.setAccessTime(LocalDateTime.now());
        accessLogMapper.insert(accessLog);
    }
}
