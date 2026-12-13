package org.example.cmsuser.integration.interaction;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.result.Result;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 交互域通知网关（阶段 4.4-C）。
 *
 * <p>把"审核结果"转成 interaction 的通知创建调用；失败时抛出异常，
 * 由消费者统一 catch（规则 35：消费者自己吞异常，避免反复重投风暴）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InteractionNotifyGateway {

    private final InteractionNotifyClient interactionNotifyClient;

    /**
     * 创建审核结果通知
     *
     * @param type             通知类型（4 下架 / 5 禁用评论 / 6 删除评论）
     * @param targetUserId     接收用户 ID
     * @param articleId        文章 ID
     * @param auditorNickname  审核员昵称
     * @param articleTitle     文章标题
     * @param reason           原因
     */
    public void notifyAuditResult(int type, Long targetUserId, Long articleId,
                                  String auditorNickname, String articleTitle, String reason) {
        Map<String, Object> body = new HashMap<>();
        body.put("type", type);
        body.put("targetUserId", targetUserId);
        body.put("articleId", articleId);
        body.put("auditorNickname", auditorNickname);
        body.put("articleTitle", articleTitle);
        body.put("reason", reason);

        Result<Void> result = interactionNotifyClient.notifyAuditResult(body);
        if (result == null || result.getCode() == null || result.getCode() != 200) {
            throw new IllegalStateException(result != null && result.getMsg() != null
                    ? result.getMsg() : "创建审计通知失败");
        }
        log.info("审计通知创建成功: type={}, targetUserId={}, articleId={}", type, targetUserId, articleId);
    }
}
