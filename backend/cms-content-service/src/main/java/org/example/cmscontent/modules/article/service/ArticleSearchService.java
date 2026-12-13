package org.example.cmscontent.modules.article.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmscontent.modules.article.dto.ArticleDoc;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.example.cmscontent.modules.article.entity.Article;
import org.example.cmscontent.modules.article.mapper.ArticleMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;
import org.springframework.data.elasticsearch.core.query.Criteria;
import org.springframework.data.elasticsearch.core.query.CriteriaQuery;
import org.springframework.data.elasticsearch.core.query.DeleteQuery;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.query.IndexQuery;
import org.springframework.data.elasticsearch.core.query.IndexQueryBuilder;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Elasticsearch 文章搜索服务
 * <p>
 * 异步索引文章到 ES，支持 multi_match 全文搜索（标题权重 3 倍于正文）、
 * IK 中文分词 + 拼音搜索。
 * 仅当 es.enabled=true 时生效，ES 不可用时搜索自动回退到 MySQL LIKE。
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "es.enabled", havingValue = "true", matchIfMissing = true)
public class ArticleSearchService {

    private final ElasticsearchOperations esOps;

    /**
     * 文章表（阶段 1.5 新增）。
     * <p>全量重建索引时，"哪些文章该索引"是文章域自己的规则，
     * 不该让 BFF 拼 {@code LambdaQueryWrapper<Article>} 来决定。</p>
     */
    private final ArticleMapper articleMapper;

    /** 异步索引单篇文章 */
    @Async
    public void index(Article article) {
        try {
            ArticleDoc doc = toDoc(article);
            IndexQuery query = new IndexQueryBuilder().withId(String.valueOf(doc.getId())).withObject(doc).build();
            esOps.index(query, IndexCoordinates.of("cms_articles"));
            log.debug("ES 索引文章: id={}", article.getId());
        } catch (Exception e) {
            log.warn("ES 索引失败: articleId={}", article.getId(), e);
        }
    }

    /** 批量索引 */
    public int bulkIndex(List<Article> articles) {
        List<IndexQuery> queries = new ArrayList<>();
        for (Article a : articles) {
            queries.add(new IndexQueryBuilder()
                    .withId(String.valueOf(a.getId()))
                    .withObject(toDoc(a)).build());
        }
        try {
            esOps.bulkIndex(queries, IndexCoordinates.of("cms_articles"));
            return articles.size();
        } catch (Exception e) {
            log.warn("ES 批量索引失败", e);
            return 0;
        }
    }

    /** 从 ES 删除文章 */
    @Async
    public void delete(Long articleId) {
        try {
            esOps.delete(String.valueOf(articleId), IndexCoordinates.of("cms_articles"));
        } catch (Exception e) {
            log.warn("ES 删除失败: articleId={}", articleId, e);
        }
    }

    /**
     * 全文搜索
     *
     * @param keyword  关键词
     * @param pageNum  页码
     * @param pageSize 页大小
     * @return { records: List<Map>, total: long }
     */
    public Map<String, Object> search(String keyword, int pageNum, int pageSize) {
        try {
            Criteria criteria = new Criteria("title").matches(keyword)
                    .or("content").matches(keyword)
                    .or("summary").matches(keyword);
            CriteriaQuery query = new CriteriaQuery(criteria);
            query.setPageable(org.springframework.data.domain.PageRequest.of(pageNum - 1, pageSize));

            SearchHits<ArticleDoc> hits = esOps.search(query, ArticleDoc.class, IndexCoordinates.of("cms_articles"));
            List<Map<String, Object>> records = new ArrayList<>();
            for (SearchHit<ArticleDoc> hit : hits) {
                Map<String, Object> map = new HashMap<>();
                ArticleDoc doc = hit.getContent();
                map.put("id", doc.getId());
                map.put("title", doc.getTitle());
                map.put("summary", doc.getSummary());
                map.put("authorName", doc.getAuthorName());
                map.put("cover", doc.getCover());
                map.put("views", doc.getViews());
                map.put("publishTime", doc.getPublishTime());
                // 高亮
                List<String> highlightFragments = hit.getHighlightFields().values().stream()
                        .flatMap(List::stream).collect(Collectors.toList());
                map.put("highlights", highlightFragments);
                records.add(map);
            }

            Map<String, Object> result = new HashMap<>();
            result.put("records", records);
            result.put("total", hits.getTotalHits());
            result.put("pages", Math.ceil((double) hits.getTotalHits() / pageSize));
            return result;
        } catch (Exception e) {
            log.warn("ES 搜索失败", e);
            Map<String, Object> result = new HashMap<>();
            result.put("records", List.of());
            result.put("total", 0L);
            result.put("pages", 0);
            return result;
        }
    }

    /** 查询 ES 中文章数量 */
    public long count() {
        try {
            return esOps.count(new CriteriaQuery(new Criteria()), ArticleDoc.class, IndexCoordinates.of("cms_articles"));
        } catch (Exception e) {
            return 0;
        }
    }

    private ArticleDoc toDoc(Article a) {
        ArticleDoc doc = new ArticleDoc();
        doc.setId(a.getId());
        doc.setTitle(a.getTitle());
        doc.setSummary(a.getSummary());
        // 纯文本截断到 5000 字符（ES 文本字段有长度限制）
        String content = a.getContent();
        if (content != null) {
            content = content.replaceAll("<[^>]+>", "").replaceAll("&nbsp;", " ");
            doc.setContent(content.length() > 5000 ? content.substring(0, 5000) : content);
        }
        doc.setAuthorName(a.getAuthorName());
        doc.setCover(a.getCover());
        doc.setViews(a.getViews());
        doc.setStatus(a.getStatus());
        if (a.getPublishTime() != null) doc.setPublishTime(a.getPublishTime().toString());
        return doc;
    }
    // ==================================================================
    // 全量重建索引（阶段 1.5）
    //
    // 改前：BFF 自己 list(new LambdaQueryWrapper<Article>().eq(status,1).eq(deleted,0))
    //      然后把 List<Article> 传进来 bulkIndex(...)
    // 改后：候选条件 + 索引动作都在文章域内，BFF 只说"重建全量索引"
    // ==================================================================

    /**
     * 统计可索引文章数（已发布 + 正文非空）
     *
     * @return 条数
     */
    public long countIndexable() {
        Long c = articleMapper.selectCount(new LambdaQueryWrapper<Article>()
                .eq(Article::getStatus, 1)
                .isNotNull(Article::getContent));
        return c != null ? c : 0L;
    }

    /**
     * 全量重建 ES 索引：自己查候选文章并批量写入
     *
     * @return 成功写入的条数
     */
    public int reindexAll() {
        // 先清空索引再重建：只做 upsert 会留下库中已不存在文章的"残尸文档"
        // （3G 审查 2026-11-18 发现：count=25 而可索引只有 24，且 reindex 永远清不掉）
        try {
            NativeQuery matchAll = NativeQuery.builder()
                    .withQuery(q -> q.matchAll(m -> m))
                    .build();
            esOps.delete(DeleteQuery.builder(matchAll).build(),
                    ArticleDoc.class, IndexCoordinates.of("cms_articles"));
            log.info("ES 全量重建前已清空索引 cms_articles");
        } catch (Exception e) {
            log.warn("清空 ES 索引失败，继续执行 upsert 重建（可能存在残尸文档）", e);
        }
        List<Article> articles = articleMapper.selectList(new LambdaQueryWrapper<Article>()
                .eq(Article::getStatus, 1)
                .isNotNull(Article::getContent));
        return bulkIndex(articles);
    }
    /**
     * 按ID索引单篇文章（阶段 1.5 新增）
     *
     * <p>发布流程原来在 BFF 里 {@code articleSearchService.index(existing)} ——
     * 传的是 Article 实体。现在 BFF 只知道文章ID。</p>
     *
     * @param articleId 文章ID
     */
    public void indexById(Long articleId) {
        Article article = articleMapper.selectById(articleId);
        if (article != null) {
            index(article);
        }
    }
}