package org.example.cmsuser.integration.interaction;

import org.example.cmsadmin.common.result.Result;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用户域调用交互域审计通知的防腐层测试。
 *
 * <p>这里不启动 Spring 上下文：只验证网关把参数组装成请求，
 * 以及交互域返回非 200 时按约定抛出异常，交给审计消费者吞掉。</p>
 */
@ExtendWith(MockitoExtension.class)
class InteractionNotifyGatewayTest {

    @Mock
    private InteractionNotifyClient interactionNotifyClient;

    @InjectMocks
    private InteractionNotifyGateway gateway;

    /**
     * 成功响应不抛异常，并把审计参数完整传给交互域。
     */
    @Test
    void notifyAuditResultSuccess() {
        when(interactionNotifyClient.notifyAuditResult(anyMap()))
                .thenReturn(Result.<Void>success());

        assertDoesNotThrow(() -> gateway.notifyAuditResult(
                4, 100L, 200L, "auditor", "article-title", "reason"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(interactionNotifyClient).notifyAuditResult(captor.capture());
        Map<String, Object> body = captor.getValue();
        assertEquals(4, body.get("type"));
        assertEquals(100L, body.get("targetUserId"));
        assertEquals(200L, body.get("articleId"));
        assertEquals("auditor", body.get("auditorNickname"));
        assertEquals("article-title", body.get("articleTitle"));
        assertEquals("reason", body.get("reason"));
    }

    /**
     * 交互域返回 code=500 时必须抛异常，让消费者记录并终止本条消息。
     */
    @Test
    void notifyAuditResultNon200Throws() {
        when(interactionNotifyClient.notifyAuditResult(anyMap()))
                .thenReturn(Result.<Void>error(500, "创建审计通知失败"));

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> gateway.notifyAuditResult(5, 100L, 200L, "auditor", "title", "reason"));

        assertEquals("创建审计通知失败", exception.getMessage());
    }

    /**
     * 客户端返回 null 时使用默认错误文案，不抛 NullPointerException。
     */
    @Test
    void notifyAuditResultNullThrowsWithDefaultMessage() {
        when(interactionNotifyClient.notifyAuditResult(anyMap())).thenReturn(null);

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> gateway.notifyAuditResult(6, 100L, 200L, "auditor", "title", "reason"));

        assertEquals("创建审计通知失败", exception.getMessage());
    }
}
