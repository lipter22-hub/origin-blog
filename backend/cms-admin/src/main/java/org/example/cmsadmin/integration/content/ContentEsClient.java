package org.example.cmsadmin.integration.content;

import org.example.cmsadmin.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

/**
 * 内容域 ES 内部 API（3F-2，Feign）
 *
 * <p>重建索引用单独的 contextId，超时在 application-dev.yml 里配 600s。</p>
 */
@FeignClient(name = "cms-content-service", contextId = "contentEsClient")
public interface ContentEsClient {

    /**
     * 搜索
     *
     * @param keyword  关键词
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @return ES 结果
     */
    @GetMapping("/internal/content/es/search")
    Result<Map<String, Object>> search(@RequestParam("keyword") String keyword,
                                       @RequestParam("pageNum") int pageNum,
                                       @RequestParam("pageSize") int pageSize);

    /**
     * ES 文档总数
     *
     * @return 文档数
     */
    @GetMapping("/internal/content/es/count")
    Result<Long> count();

    /**
     * 可索引文章数
     *
     * @return 可索引数
     */
    @GetMapping("/internal/content/es/indexable-count")
    Result<Long> countIndexable();

    /**
     * 全量重建索引（同步；BFF 异步线程 + 长超时调用）
     *
     * @return 索引成功数
     */
    @PostMapping("/internal/content/es/reindex")
    Result<Integer> reindexAll();

    /**
     * 单篇重建索引
     *
     * @param id 文章ID
     * @return 成功
     */
    @PostMapping("/internal/content/es/index/{id}")
    Result<Void> indexById(@PathVariable("id") Long id);

    /**
     * 删除索引
     *
     * @param id 文章ID
     * @return 成功
     */
    @PostMapping("/internal/content/es/delete/{id}")
    Result<Void> deleteById(@PathVariable("id") Long id);
}
