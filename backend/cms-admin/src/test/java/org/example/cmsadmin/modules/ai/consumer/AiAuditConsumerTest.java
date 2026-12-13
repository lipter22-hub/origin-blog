package org.example.cmsadmin.modules.ai.consumer;

import org.example.cmsadmin.common.mq.AiAuditMessage;
import org.example.cmsadmin.modules.ai.service.AiAuditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * AiAuditConsumer 单元测试
 *
 * <p>
 * 这个消费者是"解开 comment ↔ ai 循环依赖"的关键一环：评论模块不再调用
 * {@code AiAuditService}，改成投递消息，由它在这里把消息翻译回具体动作。
 * 所以必须保证三件事：
 * </p>
 * <ol>
 *   <li>场景/动作能正确分发到对应方法（否则审核静默失效）</li>
 *   <li>未知消息不会抛异常（否则消息会被重投）</li>
 *   <li><b>任何异常都不许冒泡</b> —— 一旦冒泡，Spring AMQP 会不停重投，
 *       形成"抛异常 → 重投 → 再抛"的风暴</li>
 * </ol>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AiAuditConsumerTest {

    @Mock private AiAuditService aiAuditService;

    private AiAuditConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new AiAuditConsumer(aiAuditService);
    }

    @Test
    @DisplayName("评论 + 审核 → 调 auditComment")
    void shouldDispatchCommentAudit() {
        consumer.handle(AiAuditMessage.commentAudit(7L));

        verify(aiAuditService).auditComment(7L);
        verify(aiAuditService, never()).analyzeSentiment(any());
        verify(aiAuditService, never()).auditArticle(any());
    }

    @Test
    @DisplayName("评论 + 情感分析 → 调 analyzeSentiment")
    void shouldDispatchCommentSentiment() {
        consumer.handle(AiAuditMessage.commentSentiment(7L));

        verify(aiAuditService).analyzeSentiment(7L);
        verify(aiAuditService, never()).auditComment(any());
    }

    @Test
    @DisplayName("文章 + 审核 → 调 auditArticle")
    void shouldDispatchArticleAudit() {
        consumer.handle(AiAuditMessage.articleAudit(9L));

        verify(aiAuditService).auditArticle(9L);
        verify(aiAuditService, never()).auditComment(any());
    }

    @Test
    @DisplayName("未知场景 → 什么都不做，也不抛异常")
    void shouldIgnoreUnknownScene() {
        AiAuditMessage msg = new AiAuditMessage("unknown", AiAuditMessage.ACTION_AUDIT, 1L);

        assertDoesNotThrow(() -> consumer.handle(msg));

        verifyNoInteractions(aiAuditService);
    }

    @Test
    @DisplayName("消息为 null / targetId 为 null → 直接返回，不抛异常")
    void shouldIgnoreInvalidMessage() {
        assertDoesNotThrow(() -> consumer.handle(null));
        assertDoesNotThrow(() -> consumer.handle(new AiAuditMessage(
                AiAuditMessage.SCENE_COMMENT, AiAuditMessage.ACTION_AUDIT, null)));

        verifyNoInteractions(aiAuditService);
    }

    @Test
    @DisplayName("审核服务抛异常 → 必须被吞掉（否则消息会无限重投）")
    void shouldSwallowException() {
        doThrow(new RuntimeException("DashScope 超时")).when(aiAuditService).auditComment(7L);

        // 关键断言：不抛出去
        assertDoesNotThrow(() -> consumer.handle(AiAuditMessage.commentAudit(7L)));
        verify(aiAuditService).auditComment(7L);
    }
}
