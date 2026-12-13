package org.example.cmsuser.integration.interaction;

import org.example.cmsadmin.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

/**
 * 交互域内部接口 Feign 客户端（阶段 4.4-C）。
 *
 * <p>审计消费者收到审计消息后，需要让 interaction-service 创建审计通知；
 * HMAC 签名由 cms-common-web 自动加；路径写在方法注解上（规则 52）。</p>
 */
@FeignClient(name = "cms-interaction-service", contextId = "interactionNotifyClient")
public interface InteractionNotifyClient {

    /**
     * 创建审核结果通知
     *
     * @param body 通知参数（type/targetUserId/articleId/auditorNickname/articleTitle/reason）
     * @return 成功结果
     */
    @PostMapping("/internal/interaction/notifications/audit-result")
    Result<Void> notifyAuditResult(@RequestBody Map<String, Object> body);
}
