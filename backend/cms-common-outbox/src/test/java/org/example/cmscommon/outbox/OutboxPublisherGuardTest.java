package org.example.cmscommon.outbox;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link OutboxPublisherGuard} 单测：确保"配置缺失 = 启动失败"，防止静默丢事件回归
 */
class OutboxPublisherGuardTest {

    /** 建一个不真正连 broker 的连接工厂（只读配置属性） */
    private CachingConnectionFactory factory(CachingConnectionFactory.ConfirmType confirmType,
                                             boolean publisherReturns) {
        CachingConnectionFactory factory = new CachingConnectionFactory("localhost");
        factory.setPublisherConfirmType(confirmType);
        factory.setPublisherReturns(publisherReturns);
        return factory;
    }

    @Test
    @DisplayName("confirm=NONE → 抛异常（否则 relay 无法判断是否真的发出去）")
    void shouldFailWhenConfirmDisabled() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> OutboxPublisherGuard.check(factory(CachingConnectionFactory.ConfirmType.NONE, true)));
        assertTrue(ex.getMessage().contains("publisher-confirm-type"));
    }

    @Test
    @DisplayName("confirm=SIMPLE → 抛异常（relay 需要 CorrelationData future，仅 CORRELATED 支持）")
    void shouldFailWhenConfirmIsSimple() {
        assertThrows(IllegalStateException.class,
                () -> OutboxPublisherGuard.check(factory(CachingConnectionFactory.ConfirmType.SIMPLE, true)));
    }

    @Test
    @DisplayName("publisher-returns=false → 抛异常（无法发现无路由消息）")
    void shouldFailWhenReturnsDisabled() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> OutboxPublisherGuard.check(factory(CachingConnectionFactory.ConfirmType.CORRELATED, false)));
        assertTrue(ex.getMessage().contains("publisher-returns"));
    }

    @Test
    @DisplayName("CORRELATED + returns=true → 通过")
    void shouldPassWhenConfiguredCorrectly() {
        assertDoesNotThrow(() -> OutboxPublisherGuard.check(
                factory(CachingConnectionFactory.ConfirmType.CORRELATED, true)));
    }
}
