package org.example.cmsai.llm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 主备模型降级链单测（阶段 5.3）。
 *
 * <p>覆盖：主模型失败切备、主模型成功不切备、双失败返回 null、备用关闭不调用。</p>
 */
class LlmChatClientTest {

    private RestTemplate restTemplate;
    private LlmChatClient client;

    private static final String PRIMARY_ANSWER = "{\"choices\":[{\"message\":{\"content\":\"primary answer\"}}]}";
    private static final String FALLBACK_ANSWER = "{\"choices\":[{\"message\":{\"content\":\"fallback answer\"}}]}";

    @BeforeEach
    void setUp() {
        restTemplate = mock(RestTemplate.class);
        client = new LlmChatClient(restTemplate);
        ReflectionTestUtils.setField(client, "primaryUrl", "https://primary.example/chat");
        ReflectionTestUtils.setField(client, "primaryKey", "primary-key");
        ReflectionTestUtils.setField(client, "primaryModel", "deepseek-chat");
        ReflectionTestUtils.setField(client, "fallbackEnabled", true);
        ReflectionTestUtils.setField(client, "fallbackUrl", "https://fallback.example/chat");
        ReflectionTestUtils.setField(client, "fallbackKey", "fallback-key");
        ReflectionTestUtils.setField(client, "fallbackModel", "qwen-plus");
    }

    @Test
    @DisplayName("主模型失败 → 备用模型成功")
    void primaryFailsFallbackSucceeds() {
        when(restTemplate.postForEntity(eq("https://primary.example/chat"), any(), eq(String.class)))
                .thenThrow(new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR));
        when(restTemplate.postForEntity(eq("https://fallback.example/chat"), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok(FALLBACK_ANSWER));

        String answer = client.chat("system", "user");

        assertEquals("fallback answer", answer);
        verify(restTemplate).postForEntity(eq("https://fallback.example/chat"), any(), eq(String.class));
    }

    @Test
    @DisplayName("主模型成功 → 不调用备用模型")
    void primarySucceedsNoFallback() {
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok(PRIMARY_ANSWER));

        String answer = client.chat("system", "user");

        assertEquals("primary answer", answer);
        verify(restTemplate).postForEntity(eq("https://primary.example/chat"), any(), eq(String.class));
        verify(restTemplate, org.mockito.Mockito.never())
                .postForEntity(eq("https://fallback.example/chat"), any(), eq(String.class));
    }

    @Test
    @DisplayName("主备都失败 → 返回 null（由 RagService 给友好文案）")
    void bothFailReturnsNull() {
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenThrow(new HttpServerErrorException(HttpStatus.BAD_GATEWAY));

        assertNull(client.chat("system", "user"));
    }

    @Test
    @DisplayName("备用关闭 → 主失败后直接 null，不再调用备用")
    void fallbackDisabled() {
        ReflectionTestUtils.setField(client, "fallbackEnabled", false);
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenThrow(new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR));

        assertNull(client.chat("system", "user"));
        verify(restTemplate, org.mockito.Mockito.never())
                .postForEntity(eq("https://fallback.example/chat"), any(), eq(String.class));
    }
}
