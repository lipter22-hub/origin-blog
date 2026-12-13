package org.example.cmsadmin.modules.ai.service.Impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.modules.ai.service.AiSummaryService;
import org.example.cmsadmin.modules.article.dto.ArticleSummaryContextDTO;
import org.example.cmsadmin.integration.content.ContentGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

/**
 * AI 摘要服务实现
 * <p>
 * 调用阿里云 DashScope（通义千问）API，为文章自动生成 100 字以内摘要。
 * 使用 @Async 异步执行，不阻塞文章发布流程。
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiSummaryServiceImpl implements AiSummaryService {

    private final ContentGateway contentGateway;

    @Value("${spring.ai.dashscope.api-key}")
    private String apiKey;

    @Value("${spring.ai.dashscope.chat.options.model:qwen-turbo}")
    private String model;

    private static final String API_URL = "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions";

    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * 异步生成文章摘要
     * <p>
     * 文章发布后，如果 summary 为空则异步调用此方法。
     * AI 生成的摘要写入 summary 字段，并标记 summary_ai=1。
     * </p>
     *
     * @param articleId 文章ID
     */
    @Override
    @Async
    public void generateSummary(Long articleId) {
        try {
            // 阶段 1.5：只取摘要需要的 4 个字段，不再拿整个 Article 实体
            // （实体里有 authorId/aiRisk/deleted/auditorId 等与摘要无关的字段）
            ArticleSummaryContextDTO article = contentGateway.getSummaryContext(articleId);
            if (article == null) {
                log.warn("AI摘要：文章 {} 不存在", articleId);
                return;
            }

            // 文章已有手动填写的摘要，不覆盖
            if (article.getSummary() != null && !article.getSummary().isEmpty()
                    && (article.getSummaryAi() == null || article.getSummaryAi() == 0)) {
                log.info("AI摘要：文章 {} 已有手动摘要，跳过", articleId);
                return;
            }

            // 提取纯文本（去除 HTML 标签）
            String text = extractText(article.getContent());
            if (text.length() < 50) {
                log.info("AI摘要：文章 {} 内容太短（{} 字），跳过", articleId, text.length());
                return;
            }

            // 调用 DashScope API
            String aiSummary = callDashScope(text);
            if (aiSummary == null || aiSummary.isEmpty()) {
                log.warn("AI摘要：文章 {} AI 返回空结果", articleId);
                return;
            }

            // 写回摘要：由文章域负责（summary / summary_ai 是 cms_article 的字段）
            contentGateway.updateAiSummary(articleId, aiSummary);

            log.info("AI摘要：文章 {} 摘要生成成功，长度 {} 字", articleId, aiSummary.length());
        } catch (Exception e) {
            log.error("AI摘要：文章 {} 生成失败", articleId, e);
        }
    }

    /**
     * 调用 DashScope Chat Completion API 生成摘要
     * <p>
     * 使用 qwen-turbo 模型，限制输出 100 字以内
     * </p>
     *
     * @param text 文章纯文本内容
     * @return AI 生成的摘要，失败返回 null
     */
    private String callDashScope(String text) {
        // 截取前 3000 字作为输入（避免 token 超限）
        String input = text.length() > 3000 ? text.substring(0, 3000) : text;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + apiKey);

        Map<String, Object> requestBody = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "system", "content", "你是一个专业的内容编辑，擅长为技术文章撰写简洁精炼的摘要。"),
                        Map.of("role", "user", "content",
                                "请为以下文章撰写一个摘要，要求：\n1. 100字以内\n2. 概括文章核心内容\n3. 语言简洁有吸引力\n4. 只返回摘要文本，不要加任何前缀或引号\n\n文章内容：\n" + input)
                ),
                "max_tokens", 200,
                "temperature", 0.5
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
                        String content = (String) message.get("content");
                        return content != null ? content.trim() : null;
                    }
                }
            }
        } catch (Exception e) {
            log.error("DashScope API 调用失败: {}", e.getMessage());
        }
        return null;
    }

    /**
     * 从 HTML 中提取纯文本
     *
     * @param html 富文本 HTML
     * @return 纯文本（去除所有标签和多余空白）
     */
    private String extractText(String html) {
        if (html == null) return "";
        return html.replaceAll("<[^>]*>", "")
                .replaceAll("&nbsp;", " ")
                .replaceAll("&lt;", "<")
                .replaceAll("&gt;", ">")
                .replaceAll("&amp;", "&")
                .replaceAll("\\s+", " ")
                .trim();
    }
}
