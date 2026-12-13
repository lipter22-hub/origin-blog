package org.example.cmsadmin.modules.ai.service.Impl;

import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.modules.ai.service.AiAuditService;
import org.example.cmsadmin.modules.ai.service.AiWritingService;
import org.example.cmsadmin.modules.article.dto.ArticleContentDTO;
import org.example.cmsadmin.integration.content.ContentGateway;
import org.example.cmsadmin.modules.comment.dto.CommentAuditDTO;
import org.example.cmsadmin.integration.interaction.InteractionGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

/**
 * AI 审核服务实现
 * <p>
 * 调用通义千问 API 判断内容是否包含色情、暴力、辱骂、广告等违规信息。
 * 结果写入对应实体的 ai_risk 字段：LOW（安全）/ MEDIUM（疑似）/ HIGH（违规）。
 * </p>
 */
@Slf4j
@Service
public class AiAuditServiceImpl implements AiAuditService {

    private final ContentGateway contentGateway;

    /**
     * 评论模块的服务接口。
     * <p>
     * <b>阶段 1.4</b>：这里原本注入的是 {@code CommentMapper}，
     * AI 模块用 {@code selectById} 取评论正文、用 {@code LambdaUpdateWrapper}
     * 自己写 {@code ai_risk} / {@code sentiment} 两个字段 ——
     * 等于 AI 模块知道了 {@code cms_comment} 的表结构。
     * 现在改成调用评论域的语义接口：取审核内容、写风险等级、写情感结果。
     * </p>
     *
     * <p>
     * ✅ <b>阶段 1.11 更新：循环依赖已解开，这里不再需要 {@code @Lazy}</b>
     * </p>
     * <p>
     * 1.4 把 {@code CommentMapper} 换成 {@code CommentService} 后曾经形成环：
     * {@code CommentServiceImpl → AiAuditService → CommentService → ...}
     * （改前那一环是 Mapper，不是 Spring bean，所以没成环）。
     * 当时只能靠 {@code @Lazy} 让项目启动，是<b>临时方案</b>。
     * </p>
     * <p>
     * 现在评论模块改成"保存后往 {@code ai.audit.queue} 投递一条消息"
     * （见 {@code common.mq.AiAuditMessage} / {@code ai.consumer.AiAuditConsumer}），
     * 不再 import {@code AiAuditService}，于是依赖只剩单向：
     * </p>
     * <pre>
     * comment ──发消息──> [ai.audit.queue] ──> ai          （不再有 ai → comment → ai）
     * ai      ──写回──> CommentService                    （这条保留：表的主人负责写）
     * </pre>
     * <p>
     * 所以这里的 {@code CommentService} 现在是<b>普通注入</b>。
     * 去掉 {@code @Lazy} 本身就是"环已解开"的验证 —— 如果环还在，启动会立刻报
     * {@code BeanCurrentlyInCreationException}。
     * </p>
     */
    private final InteractionGateway interactionGateway;

    @Lazy
    private final AiWritingService aiWritingService;

    /**
     * 注意：{@code @Lazy} 必须加在<b>构造器参数</b>上。
     * 这个类用的是显式构造器注入，字段上的 {@code @Lazy} 完全不生效 ——
     * 第一版就是加错位置，导致启动仍然报 BeanCurrentlyInCreationException。
     */
    public AiAuditServiceImpl(ContentGateway contentGateway,
                              InteractionGateway interactionGateway,
                              @Lazy AiWritingService aiWritingService) {
        this.contentGateway = contentGateway;
        this.interactionGateway = interactionGateway;
        this.aiWritingService = aiWritingService;
    }

    @Value("${spring.ai.dashscope.api-key}")
    private String apiKey;

    @Value("${spring.ai.dashscope.chat.options.model:qwen-turbo}")
    private String model;

    private static final String API_URL = "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions";

    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * 审核评论内容（异步）
     * <p>
     * 在 createComment 后调用，不阻塞评论发表流程
     * </p>
     */
    // 注意：这里【不再】加 @Async。
    //
    // 改成 MQ 之后异步边界已经由队列提供，再加 @Async 会变成"双重异步"：
    // 消费者拿到消息 → 调本方法 → 方法立刻返回 → 消息被 ack
    // → 真正的工作还在异步线程池里跑。
    // 一旦此刻进程崩溃，消息已经 ack 掉了，这次审核就永远丢了 ——
    // 等于把 MQ 的"至少一次"降级成"至多一次"。
    //
    // 现在方法同步执行：审核跑完（内部已 try/catch，不会抛出）方法才返回，
    // 消息才被 ack。慢一点，但语义正确。
    @Override
    public void auditComment(Long commentId) {
        try {
            CommentAuditDTO comment = interactionGateway.auditContent(commentId);
            if (comment == null || comment.getContent() == null) return;

            String text = stripHtml(comment.getContent());
            if (text.length() < 3) return; // 太短不审

            String risk = callAuditApi("评论", text);
            if (risk != null) {
                // 写入风险等级的细节（字段名、更新语句）由评论模块负责
                interactionGateway.updateCommentAiRisk(commentId, risk);
                log.info("AI审核：评论 {} 风险等级 = {}", commentId, risk);
            }
        } catch (Exception e) {
            log.error("AI审核：评论 {} 审核失败", commentId, e);
        }
    }

    /**
     * 审核文章内容（异步）
     * <p>
     * 在 publishDraft 后调用，不阻塞发布流程
     * </p>
     */
    // 注意：这里【不再】加 @Async。
    //
    // 改成 MQ 之后异步边界已经由队列提供，再加 @Async 会变成"双重异步"：
    // 消费者拿到消息 → 调本方法 → 方法立刻返回 → 消息被 ack
    // → 真正的工作还在异步线程池里跑。
    // 一旦此刻进程崩溃，消息已经 ack 掉了，这次审核就永远丢了 ——
    // 等于把 MQ 的"至少一次"降级成"至多一次"。
    //
    // 现在方法同步执行：审核跑完（内部已 try/catch，不会抛出）方法才返回，
    // 消息才被 ack。慢一点，但语义正确。
    @Override
    public void auditArticle(Long articleId) {
        try {
            ArticleContentDTO article = contentGateway.getArticleContent(articleId);
            if (article == null || article.getContent() == null) return;

            String text = stripHtml(article.getContent());
            if (text.length() < 50) return; // 太短不审

            String risk = callAuditApi("文章", text);
            if (risk != null) {
                // 写入 ai_risk 的细节由文章模块负责（原来是这里自己拼 LambdaUpdateWrapper）
                contentGateway.updateAiRisk(articleId, risk);
                log.info("AI审核：文章 {} 风险等级 = {}", articleId, risk);
            }
        } catch (Exception e) {
            log.error("AI审核：文章 {} 审核失败", articleId, e);
        }
    }

    /**
     * 调用 DashScope API 进行内容审核
     *
     * @param type "评论" 或 "文章"
     * @param text 纯文本内容（截取前 2000 字）
     * @return LOW / MEDIUM / HIGH，失败返回 null
     */
    private String callAuditApi(String type, String text) {
        String input = text.length() > 2000 ? text.substring(0, 2000) : text;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + apiKey);

        String prompt = String.format(
                "你是一个内容安全审核助手。请判断以下%s内容是否包含违规信息（色情、暴力、辱骂、诈骗广告、人身攻击等）。\n\n" +
                "判断标准：\n" +
                "- 内容完全正常、教育性、技术讨论 → 返回 LOW\n" +
                "- 内容存在擦边、可疑但不明确违规 → 返回 MEDIUM\n" +
                "- 内容明显包含色情、暴力威胁、辱骂、虚假广告 → 返回 HIGH\n\n" +
                "请只返回一个词：LOW、MEDIUM 或 HIGH。不要返回任何其他内容。\n\n" +
                "%s内容：\n%s", type, type, input);

        Map<String, Object> requestBody = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "user", "content", prompt)
                ),
                "max_tokens", 10,
                "temperature", 0.1
        );

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(API_URL, entity, Map.class);
            Map<String, Object> body = response.getBody();
            if (body != null) {
                List<Map<String, Object>> choices = (List<Map<String, Object>>) body.get("choices");
                if (choices != null && !choices.isEmpty()) {
                    Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
                    if (message != null) {
                        String content = ((String) message.get("content")).trim().toUpperCase();
                        // 标准化返回值为 LOW / MEDIUM / HIGH
                        if (content.contains("LOW")) return "LOW";
                        if (content.contains("MEDIUM")) return "MEDIUM";
                        if (content.contains("HIGH")) return "HIGH";
                        return content; // 原始返回值
                    }
                }
            }
        } catch (Exception e) {
            log.error("AI审核 API 调用失败: {}", e.getMessage());
        }
        return null;
    }

    /**
     * 去除 HTML 标签，提取纯文本
     */
    private String stripHtml(String html) {
        if (html == null) return "";
        return html.replaceAll("<[^>]*>", "")
                .replaceAll("&nbsp;", " ")
                .replaceAll("&lt;", "<")
                .replaceAll("&gt;", ">")
                .replaceAll("&amp;", "&")
                .replaceAll("\\s+", " ")
                .trim();
    }

    @Override
    public void analyzeSentiment(Long commentId) {
        try {
            log.info("情感分析开始: commentId={}", commentId);
            CommentAuditDTO comment = interactionGateway.auditContent(commentId);
            if (comment == null || comment.getContent() == null) return;
            String result = aiWritingService.execute("sentiment", comment.getContent().trim(), null);
            if (result == null) return;
            // 结果可能是 "1"、"0"、"2" 或含有多余字符
            result = result.replaceAll("[^0-2]", "").trim();
            Integer sentiment = result.isEmpty() ? null : Integer.parseInt(result.substring(0, 1));
            if (sentiment != null && (sentiment == 0 || sentiment == 1 || sentiment == 2)) {
                interactionGateway.updateCommentSentiment(commentId, sentiment);
                log.info("情感分析完成: commentId={}, sentiment={}", commentId, sentiment);
            }
        } catch (Exception e) {
            log.warn("情感分析失败: commentId={}", commentId, e);
        }
    }
}
