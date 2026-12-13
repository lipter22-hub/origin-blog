package org.example.cmsai.llm;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * LLM HTTP 客户端配置（阶段 5.3）。
 *
 * <p>原来 {@code RagService} 里直接 {@code new RestTemplate()}，没有任何超时：
 * 模型端挂起时线程会永久阻塞，BFF 的熔断根本等不到失败。这里统一配置连接/读超时
 * （默认 3s / 15s，可用 {@code AI_CHAT_CONNECT_TIMEOUT} / {@code AI_CHAT_READ_TIMEOUT} 覆盖）。</p>
 */
@Configuration
public class LlmHttpConfig {

    /**
     * LLM/Embedding 共用的 RestTemplate（带超时）
     *
     * @param connectTimeoutMs 连接超时（毫秒）
     * @param readTimeoutMs    读超时（毫秒）
     * @return RestTemplate
     */
    @Bean
    public RestTemplate llmRestTemplate(@Value("${ai.chat.connect-timeout:3000}") int connectTimeoutMs,
                                        @Value("${ai.chat.read-timeout:15000}") int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        return new RestTemplate(factory);
    }
}
