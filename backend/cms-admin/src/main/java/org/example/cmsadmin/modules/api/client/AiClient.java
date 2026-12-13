package org.example.cmsadmin.modules.api.client;

import org.example.cmscontracts.ai.AskRequest;
import org.example.cmscontracts.ai.IndexArticleCommand;
import org.example.cmscontracts.ai.ReindexAccepted;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;
import java.util.Map;

/**
 * ai-service 的 Feign 客户端（阶段 3.4）
 *
 * <h3>为什么接口放在主站、不放在 cms-api-contracts</h3>
 * <p>
 * 契约模块被<b>两端</b>依赖。如果把 {@code @FeignClient} 放进去，
 * 服务端（ai-service）也会被迫依赖 spring-cloud-openfeign ——
 * 它明明不需要调用别人，却被拖进一个客户端库。
 * </p>
 * <p>
 * 所以分工是：契约模块只放<b>数据形状</b>，Feign 接口留在<b>调用方</b>。
 * </p>
 *
 * <h3>地址怎么来</h3>
 * <p>
 * {@code url} 留空 = 走 Nacos 服务发现（阶段 3.2 起是默认行为）；
 * 配置项 {@code ai.service.url} 一旦有值就<b>直连</b>——这是留给
 * 本地调试和"注册中心挂了"时的紧急回滚开关（见 docs/阶段3.2-Nacos施工手册.md §5）。
 * </p>
 */
@FeignClient(name = "cms-ai-service", url = "${ai.service.url:}", contextId = "aiClient")
public interface AiClient {

    /**
     * RAG 问答
     *
     * @param request 问题
     * @return { answer: "..." }
     */
    @PostMapping("/internal/ai/ask")
    Map<String, String> ask(@RequestBody AskRequest request);

    /**
     * 索引单篇文章（发布文章时调用）
     *
     * @param command 文章 id + 纯文本
     * @return true=成功
     */
    @PostMapping("/internal/ai/index")
    Boolean index(@RequestBody IndexArticleCommand command);

    /**
     * 相似文章 id 列表
     *
     * @param articleId 当前文章 id
     * @return 相似文章 id
     */
    @GetMapping("/internal/ai/similar/{articleId}")
    List<Long> similar(@PathVariable("articleId") Long articleId);

    /**
     * 受理全量重建（把候选清单一次性推给 ai-service）
     *
     * @param commands 候选文章
     * @return 受理结果
     */
    @PostMapping("/internal/ai/reindex")
    ReindexAccepted startReindex(@RequestBody List<IndexArticleCommand> commands);

    /**
     * 查询重建进度
     *
     * @param taskId 任务 id
     * @return 任务视图（不存在时 Feign 会抛 FeignException.NotFound，由调用方转成业务错误）
     */
    @GetMapping("/internal/ai/reindex/{taskId}")
    Map<String, Object> reindexStatus(@PathVariable("taskId") String taskId);
}
