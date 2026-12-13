package org.example.cmsadmin.modules.api.client;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.resilience.ResilienceExecutor;
import org.example.cmscontracts.ai.AskRequest;
import org.example.cmscontracts.ai.IndexArticleCommand;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * ai-service 调用的降级网关（阶段 3.6 引入，5.2 迁移为程序化熔断）。
 *
 * <h3>为什么包一层普通 Bean，而不是在 {@link AiClient} 上加注解</h3>
 * <p>
 * {@code AiClient} 是 Feign 生成的<b>动态代理 Bean</b>，再叠一层 Spring AOP 容易出
 * "注解不生效/被代理两次"的问题；而且接口上贴熔断注解会让契约和治理逻辑耦合。
 * 包一层普通 {@code @Component} 最稳：熔断由 {@link ResilienceExecutor} 程序化执行，
 * fallback 也能单独写单测。
 * </p>
 *
 * <h3>为什么只包 ask / similar / index</h3>
 * <ul>
 *   <li>{@code ask}/{@code similar}：用户端热路径，失败要快速返回降级，不能干等 60 秒</li>
 *   <li>{@code index}：发文时自动索引，失败返回 {@code false} 让上层只记日志，不影响发布</li>
 *   <li>{@code startReindex}/{@code reindexStatus}：<b>刻意不包</b>——低频管理操作，
 *       失败必须明确报错（返回 null / 空对象反而更难排查），继续走原始 {@link AiClient}</li>
 * </ul>
 *
 * <h3>熔断状态与配置</h3>
 * <p>
 * 三个方法共用同一个断路器 {@code ai}（同一下游 ai-service）。阈值/开关在
 * {@code cms.resilience.ai.*}（阶段 5.1 接 Nacos 后只改配置来源，键名不变）。
 * {@code cms.resilience.ai.enabled=false} 时直接调用，供 A/B 压测热切换。
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiGateway {

    /** 降级文案：与全局异常处理保持一致的措辞，前端无需区分来源 */
    private static final String UNAVAILABLE = "AI 服务暂时不可用，请稍后再试";

    private final AiClient aiClient;
    private final ResilienceExecutor resilience;

    /**
     * RAG 问答（用户端热路径）
     *
     * @param request 问题
     * @return 形如 { answer: "..." }；熔断期间返回降级文案
     */
    public Map<String, String> ask(AskRequest request) {
        return resilience.executeAi(() -> aiClient.ask(request), t -> askFallback(request, t));
    }

    /**
     * 相似文章检索（文章详情页）
     *
     * @param articleId 当前文章 ID
     * @return 相似文章 ID 列表；熔断期间返回<b>空列表</b>（页面上就是"没有相关推荐"，用户无感）
     */
    public List<Long> similar(Long articleId) {
        return resilience.executeAi(() -> aiClient.similar(articleId), t -> similarFallback(articleId, t));
    }

    /**
     * 单篇索引（发文后自动同步到 Milvus）
     *
     * @param command 文章 ID + 纯文本
     * @return true 表示索引成功；熔断期间返回 false（上层只记日志，不阻断发布）
     */
    public Boolean index(IndexArticleCommand command) {
        return resilience.executeAi(() -> aiClient.index(command), t -> indexFallback(command, t));
    }

    // ==================== fallback（包级可见，方便单测直接调） ====================

    Map<String, String> askFallback(AskRequest request, Throwable t) {
        log.warn("AI 问答熔断降级: {}", t.toString());
        return Map.of("answer", UNAVAILABLE);
    }

    List<Long> similarFallback(Long articleId, Throwable t) {
        log.warn("AI 相似检索熔断降级: articleId={}, {}", articleId, t.toString());
        return Collections.emptyList();
    }

    Boolean indexFallback(IndexArticleCommand command, Throwable t) {
        log.warn("AI 索引熔断降级: {}", t.toString());
        return Boolean.FALSE;
    }
}
