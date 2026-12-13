package org.example.cmsadmin.modules.api.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.integration.content.ContentGateway;
import org.example.cmsadmin.modules.api.client.AiGateway;
import org.example.cmsadmin.modules.article.dto.ArticleCardDTO;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * AI 推荐文章接口
 * <p>
 * 基于 Milvus 向量相似度检索与当前文章语义最相关的文章。
 * </p>
 */
@RestController
@RequestMapping("/public")
@RequiredArgsConstructor
public class PublicAiRecommendController {

    /** 阶段 3.6：带熔断；跳闸时返回空列表（页面表现为"暂无推荐"） */
    private final AiGateway aiGateway;
    /** 3F-3：内容域调用适配层 */
    private final ContentGateway contentGateway;

    /**
     * 获取 AI 推荐的相关文章
     *
     * @param articleId 当前文章ID
     * @return 最多 3 篇相似文章
     */
    @GetMapping("/articles/{articleId}/similar")
    public Result<List<ArticleCardDTO>> similar(@PathVariable Long articleId) {
        // 从 Milvus 搜索相似文章
        List<Long> similarIds = aiGateway.similar(articleId);
        if (similarIds.isEmpty()) {
            return Result.success(Collections.emptyList());
        }

        // 阶段 1.10：改为要"卡片"而不是实体。
        // 改造前是 selectBatchIds 拿整行实体再手动 setContent(null)，
        // 结果 auditorId / deleted / aiRisk 这些内部字段也会被序列化给前端。
        return Result.success(contentGateway.getRecommendCards(similarIds));
    }
}
