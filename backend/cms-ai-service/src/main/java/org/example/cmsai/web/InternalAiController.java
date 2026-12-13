package org.example.cmsai.web;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsai.rag.RagReindexJob;
import org.example.cmsai.rag.RagService;
import org.example.cmscontracts.ai.AskRequest;
import org.example.cmscontracts.ai.IndexArticleCommand;
import org.example.cmscontracts.ai.ReindexAccepted;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 内部 AI 接口（只给主站/BFF 调用，不直接暴露给前端）
 *
 * <h3>路径为什么带 /internal</h3>
 * <p>
 * 语义上这些接口"不是公共 API"，将来网关按 {@code /internal/**} 一律拒绝外部访问，
 * 只放行服务间调用。现在就按这个约定命名，避免以后改名。
 * </p>
 *
 * <h3>这里没有鉴权/限流</h3>
 * <p>
 * 鉴权和限流是<b>入口</b>的职责，主站已经做了（JWT 校验 + @RateLimit）。
 * 本服务监听的 8085 在开发期绑定 127.0.0.1；上生产后由网关挡住外部访问。
 * 这也是"每个模块各司其职"的体现：能力服务不该重复实现入口逻辑。
 * </p>
 */
@Slf4j
@RestController
@RequestMapping("/internal/ai")
@RequiredArgsConstructor
public class InternalAiController {

    private final RagService ragService;
    private final RagReindexJob reindexJob;

    /**
     * 存活探针（用于确认服务本身起来了，不碰 Milvus/DashScope）
     *
     * @return pong
     */
    @GetMapping("/ping")
    public Map<String, String> ping() {
        return Map.of("status", "ok", "service", "cms-ai-service");
    }

    /**
     * RAG 问答
     *
     * @param request 问题
     * @return 答案（一个大模型生成的文本）
     */
    @PostMapping("/ask")
    public Map<String, String> ask(@RequestBody AskRequest request) {
        String answer = ragService.ask(request.getQuestion().trim());
        return Map.of("answer", answer);
    }

    /**
     * 索引单篇文章（发布文章时主站调用）
     *
     * @param command 文章 id + 纯文本
     * @return true=成功
     */
    @PostMapping("/index")
    public boolean index(@RequestBody IndexArticleCommand command) {
        return ragService.indexArticle(command.getArticleId(), command.getContent());
    }

    /**
     * 相似文章 id 列表（主站拿 id 自己拼卡片）
     *
     * @param articleId 当前文章 id
     * @return 相似文章 id（可能为空）
     */
    @GetMapping("/similar/{articleId}")
    public List<Long> similar(@PathVariable Long articleId) {
        return ragService.findSimilarArticles(articleId);
    }

    /**
     * 受理全量重建（异步）
     *
     * @param commands 主站推来的候选文章
     * @return 202 + { taskId, total, status }
     */
    @PostMapping("/reindex")
    public ResponseEntity<ReindexAccepted> reindex(@RequestBody List<IndexArticleCommand> commands) {
        try {
            ReindexAccepted accepted = reindexJob.start(commands);
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(accepted);
        } catch (IllegalStateException e) {
            // 已有重建在跑：409 让调用方区分"冲突"和"服务故障"
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
    }

    /**
     * 查询重建进度
     *
     * @param taskId 任务 id
     * @return 任务视图；不存在返回 404
     */
    @GetMapping("/reindex/{taskId}")
    public ResponseEntity<Map<String, Object>> reindexStatus(@PathVariable String taskId) {
        Map<String, Object> view = reindexJob.status(taskId);
        if (view == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok(view);
    }
}
