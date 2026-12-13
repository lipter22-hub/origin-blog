package org.example.cmscontent.internal.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontent.modules.article.service.ArticleSearchService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 内容域内部 ES 接口（3F-1）
 *
 * <h3>为什么 ES 编排还在 BFF</h3>
 * <p>
 * 重建索引的"抢锁 + Redis 任务快照 + 异步执行器"留在 admin BFF（改动最小、taskId 轮询协议不变），
 * 只有真正读写 ES 的动作在这里。admin 侧给 reindex 单独配长读超时 Feign 客户端。
 * </p>
 */
@RestController
@RequestMapping("/internal/content/es")
@RequiredArgsConstructor
public class InternalEsController {

    private final ArticleSearchService articleSearchService;

    /**
     * 搜索文章
     *
     * @param keyword  关键词
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @return ES 结果（records/total）
     */
    @GetMapping("/search")
    public Result<Map<String, Object>> search(@RequestParam String keyword,
                                              @RequestParam int pageNum,
                                              @RequestParam int pageSize) {
        return Result.success(articleSearchService.search(keyword, pageNum, pageSize));
    }

    /**
     * ES 文档总数
     *
     * @return 文档数
     */
    @GetMapping("/count")
    public Result<Long> count() {
        return Result.success(articleSearchService.count());
    }

    /**
     * 可索引文章数（重建索引受理阶段用）
     *
     * @return 可索引文章数
     */
    @GetMapping("/indexable-count")
    public Result<Long> countIndexable() {
        return Result.success(articleSearchService.countIndexable());
    }

    /**
     * 全量重建索引（同步执行；admin 异步线程 + 长读超时调用）
     *
     * @return 索引成功的文章数
     */
    @PostMapping("/reindex")
    public Result<Integer> reindexAll() {
        return Result.success(articleSearchService.reindexAll());
    }

    /**
     * 单篇重建索引（发布后调用）
     *
     * @param id 文章ID
     * @return 成功
     */
    @PostMapping("/index/{id}")
    public Result<Void> indexById(@PathVariable Long id) {
        articleSearchService.indexById(id);
        return Result.success(null);
    }

    /**
     * 删除单篇索引（删除文章后调用）
     *
     * @param id 文章ID
     * @return 成功
     */
    @PostMapping("/delete/{id}")
    public Result<Void> deleteById(@PathVariable Long id) {
        articleSearchService.delete(id);
        return Result.success(null);
    }
}
