package org.example.cmsadmin.modules.api.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.annotation.RateLimit;
import feign.FeignException;
import org.example.cmsadmin.modules.api.client.AiClient;
import org.example.cmsadmin.modules.api.client.AiGateway;
import org.example.cmscontracts.ai.AskRequest;
import org.example.cmscontracts.ai.IndexArticleCommand;
import org.example.cmscontracts.ai.ReindexAccepted;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.integration.content.ContentGateway;
import org.example.cmsadmin.modules.article.dto.ArticleContentDTO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.example.cmsadmin.modules.ai.service.AiWritingService;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;

/**
 * 公开 AI API（用户端使用，需 JWT 登录）
 * <p>
 * 提供 AI 写作辅助功能：标题建议、润色、扩写、缩写、改语气、智能续写。
 * 路径 /public/ai/** 在 SecurityConfig 中放行，登录校验在方法内完成。
 * </p>
 */
@Slf4j
@RestController
@RequestMapping("/public/ai")
@RequiredArgsConstructor
public class PublicAiController {

    private final AiWritingService aiWritingService;
    /** 阶段 3.6：带熔断的 AI 调用（问答走这里，跳闸时快速返回降级文案） */
    private final AiGateway aiGateway;
    /** 重建任务仍走原始 Feign 客户端：低频管理操作，失败要明确报错，不做静默降级 */
    private final AiClient aiClient;
    /** 3F-3：内容域调用适配层 */
    private final ContentGateway contentGateway;


    /**
     * AI 写作辅助接口
     * <p>
     * 接收 action（操作类型）、content（输入文本）、options（可选参数），
     * 返回 AI 生成的文本。
     * </p>
     *
     * @param params { action: "title_suggest"|"polish"|"expand"|"condense"|"tone"|"continue",
     *                content: "输入文本",
     *                options: "可选参数" }
     * @return { result: "AI 生成的文本" }
     */
    @PostMapping("/write")
    @RateLimit(capacity = 10, refillRate = 5, refillPeriod = 60)  // 每分钟 10 次，防止 API 费用失控
    public Result<Map<String, String>> write(@RequestBody Map<String, Object> params) {
        // JWT 登录校验
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            throw new BusinessException(401, "请先登录后再使用 AI 写作功能");
        }

        String action = (String) params.getOrDefault("action", "polish");
        String content = (String) params.getOrDefault("content", "");
        String options = (String) params.getOrDefault("options", null);

        if (content == null || content.trim().isEmpty()) {
            throw new BusinessException("请输入或选中文本内容");
        }

        String result = aiWritingService.execute(action, content, options);
        return Result.success(Map.of("result", result));
    }

    /**
     * RAG 知识库问答
     * <p>
     * 基于已发布文章的知识库，使用向量检索 + 大模型生成回答。
     * 无需 JWT 登录（公开访问）。
     * </p>
     *
     * @param params { question: "用户问题" }
     * @return { answer: "AI 回答" }
     */
    @PostMapping("/ask")
    @RateLimit(capacity = 10, refillRate = 5, refillPeriod = 60)
    public Result<Map<String, String>> ask(@RequestBody Map<String, String> params) {
        String question = params.get("question");
        if (question == null || question.trim().isEmpty()) {
            throw new BusinessException("请输入问题");
        }
        String answer = aiGateway.ask(new AskRequest(question.trim())).get("answer");
        return Result.success(Map.of("answer", answer));
    }

    /**
     * AI 助手对话（CMS 操作 + 知识问答）
     * <p>
     * 涉及 Function Calling 可能多次 API 调用，费用高于普通调用，限流更严格。
     * 需要登录态以提供个人数据查询。
     * </p>
     */
    @PostMapping("/assistant")
    @RateLimit(capacity = 8, refillRate = 4, refillPeriod = 60)
    public Result<Map<String, String>> assistant(@RequestBody Map<String, String> params) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            throw new BusinessException(401, "请先登录后再使用 AI 助手");
        }
        String question = params.get("question");
        if (question == null || question.trim().isEmpty()) throw new BusinessException("请输入问题");
        String answer = aiWritingService.execute("assistant", question.trim(), null);
        return Result.success(Map.of("answer", answer));
    }

    /**
     * AI 助手对话（流式 SSE）
     * <p>
     * 逐 token 写入 + flush，前端即时看到打字机效果。
     * 与非流式版本同价（都走 Function Calling），所以限流参数保持一致。
     * </p>
     */
    @PostMapping(value = "/assistant/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @RateLimit(capacity = 8, refillRate = 4, refillPeriod = 60)
    public StreamingResponseBody assistantStream(@RequestBody Map<String, String> params) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            throw new BusinessException(401, "请先登录后再使用 AI 助手");
        }
        String question = params.get("question");
        if (question == null || question.trim().isEmpty()) throw new BusinessException("请输入问题");

        return outputStream -> {
            Flux<String> stream = aiWritingService.streamAssistant(question.trim());
            CountDownLatch latch = new CountDownLatch(1);

            stream.subscribe(
                    token -> {
                        try {
                            writeSseFrame(outputStream, toSseFrame(token));
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    },
                    // 没有 error consumer 时，Reactor 只会把异常打日志，
                    // 客户端看到的是"流突然断了却不知道为什么"。
                    // 这里显式补一个，转成 SSE 的 error 事件发出去。
                    error -> {
                        log.error("AI 流式输出失败", error);
                        try {
                            writeSseFrame(outputStream, "event: error\ndata:"
                                    + "AI 服务暂时不可用，请稍后重试。".replace("\n", "") + "\n\n");
                        } catch (IOException ioException) {
                            log.warn("写出 SSE 错误事件失败", ioException);
                        } finally {
                            latch.countDown();
                        }
                    },
                    // 正常结束：补一个 [DONE] 哨兵，前端才能区分"正常收完"和"中途断线"
                    () -> {
                        try {
                            writeSseFrame(outputStream, "data:[DONE]\n\n");
                        } catch (IOException e) {
                            log.warn("写出 SSE 结束标记失败", e);
                        } finally {
                            latch.countDown();
                        }
                    });

            try {
                latch.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        };
    }

    /**
     * 批量重建 RAG 知识库索引（异步）
     * <p>
     * 为什么是 POST 而不是 GET：这是一次<b>会改变服务端状态的写操作</b>，
     * 而且每次执行都会真实调用 Embedding API（花钱、耗时分钟级）。
     * GET 会被浏览器预取、爬虫抓取、地址栏回车触发，后果是白花钱。
     * </p>
     * <p>
     * 为什么异步：全量文章逐篇串行调 Embedding，几百篇就是几分钟。
     * 同步执行会一直占着 Tomcat 工作线程，并让调用方以为请求挂了。
     * 这里只做"受理"，立刻返回 taskId，用 status 接口轮询进度。
     * </p>
     *
     * @return 202 + { taskId, status, total, statusUrl }
     */
    @PostMapping("/reindex")
    @RateLimit(capacity = 1, refillRate = 1, refillPeriod = 300)
    public ResponseEntity<Result<Map<String, Object>>> reindex() {
        // /public/** 在 SecurityConfig 里整体放行，所以权限必须在这里自己校验。
        // 注释写"仅管理员可调用"但代码不校验，是最典型的"文档与实现不一致"。
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new BusinessException(401, "请先登录");
        }
        if (!"admin".equals(principal.getRole())) {
            log.warn("非管理员尝试重建知识库索引: userId={}, role={}", principal.getId(), principal.getRole());
            throw new BusinessException("仅管理员可重建知识库索引");
        }

        // 候选清单由文章域提供（id + 内容）：主站只做一次转换，不替 ai-service 编排循环
        List<ArticleContentDTO> articles = contentGateway.listIndexableArticles();
        List<IndexArticleCommand> commands = articles.stream()
                .map(a -> new IndexArticleCommand(a.getId(), stripHtml(a.getContent())))
                .toList();

        ReindexAccepted accepted;
        try {
            // 一次调用把整批推给 ai-service：锁、进度、循环都在那边
            accepted = aiClient.startReindex(commands);
        } catch (FeignException.Conflict e) {
            // 409 = ai-service 那边已有重建在跑（分布式锁没抢到）
            throw new BusinessException("已有重建任务正在执行，请稍后查询进度");
        }

        log.info("RAG 重建任务已受理: taskId={}, total={}, operatorId={}",
                accepted.getTaskId(), accepted.getTotal(), principal.getId());

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Result.success(Map.of(
                "taskId", accepted.getTaskId(),
                "status", accepted.getStatus(),
                "total", accepted.getTotal(),
                "statusUrl", "/public/ai/reindex/" + accepted.getTaskId())));
    }

    /**
     * 去掉 HTML 标签，得到用于向量化的纯文本
     *
     * <p>清洗规则留在调用方（文章域在上游），ai-service 只接收干净的文本 ——
     * 避免两边各有一套清洗逻辑、结果不一致。</p>
     *
     * @param html 富文本
     * @return 纯文本
     */
    private String stripHtml(String html) {
        return html == null ? "" : html.replaceAll("<[^>]+>", "").replaceAll("&nbsp;", " ");
    }

    /**
     * 查询重建任务进度
     *
     * @param taskId 受理时返回的任务 ID
     * @return 任务状态快照；任务不存在时返回错误
     */
    @GetMapping("/reindex/{taskId}")
    public Result<Map<String, Object>> reindexStatus(@PathVariable String taskId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new BusinessException(401, "请先登录");
        }
        if (!"admin".equals(principal.getRole())) {
            throw new BusinessException("仅管理员可查询重建任务");
        }
        Map<String, Object> view;
        try {
            view = aiClient.reindexStatus(taskId);
        } catch (FeignException.NotFound e) {
            throw new BusinessException("任务不存在或已过期");
        }
        return Result.success(view);
    }

    /**
     * 把一个大模型 token 包装成符合 SSE 协议的事件帧。
     * <p>
     * SSE 里 {@code data:} 字段的值<b>不能含裸换行</b>：换行会被解析成"字段结束"，
     * 下一行若没有冒号就会被当成字段名解析失败 → 内容被浏览器静默丢弃。
     * 而大模型输出（尤其 Markdown 列表、代码块）几乎必然带换行，
     * 所以必须按行拆分，每行各加一个 {@code data:} 前缀。
     * </p>
     *
     * @param token 大模型返回的一个片段，可能含 \n / \r\n / \r
     * @return 一个完整的 SSE 事件帧；token 为空时返回空串（空帧会被前端当成流结束）
     */
    static String toSseFrame(String token) {
        if (token == null || token.isEmpty()) {
            return "";
        }
        // 统一换行符：SSE 只认 LF，裸 CR 也会被解析成行分隔符
        String normalized = token.replace("\r\n", "\n").replace('\r', '\n');
        String[] lines = normalized.split("\n", -1);
        StringBuilder sb = new StringBuilder(normalized.length() + lines.length * 6 + 2);
        for (String line : lines) {
            sb.append("data:").append(line).append('\n');
        }
        // 空行 = 事件结束
        sb.append('\n');
        return sb.toString();
    }

    /**
     * 把已经成帧的内容写出去并 flush，保证前端即时收到
     *
     * @param outputStream 响应输出流
     * @param frame        已格式化的 SSE 帧，空串直接跳过
     * @throws IOException 写出失败
     */
    private static void writeSseFrame(OutputStream outputStream, String frame) throws IOException {
        if (frame.isEmpty()) {
            return;
        }
        outputStream.write(frame.getBytes(StandardCharsets.UTF_8));
        outputStream.flush();
    }
}

