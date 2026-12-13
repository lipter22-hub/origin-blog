package org.example.cmsadmin.integration.content;

import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.modules.series.dto.SeriesBriefDTO;
import org.example.cmsadmin.modules.series.dto.SeriesCreateParam;
import org.example.cmsadmin.modules.series.vo.SeriesVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 内容域系列内部 API（3F-2，Feign）
 *
 * <p>对应内容域 {@code InternalSeriesController}。</p>
 */
@FeignClient(name = "cms-content-service", contextId = "contentSeriesClient")
public interface ContentSeriesClient {

    /**
     * 作者的全部系列
     *
     * @param authorId 作者ID
     * @return 系列列表
     */
    @GetMapping("/internal/content/series/author/{authorId}")
    Result<List<SeriesVO>> getAuthorSeries(@PathVariable("authorId") Long authorId);

    /**
     * 系列详情
     *
     * @param seriesId 系列ID
     * @return 系列详情
     */
    @GetMapping("/internal/content/series/{seriesId}")
    Result<SeriesVO> getSeriesDetail(@PathVariable("seriesId") Long seriesId);

    /**
     * 系列内上一篇/下一篇
     *
     * @param seriesId  系列ID
     * @param articleId 当前文章ID
     * @return 导航
     */
    @GetMapping("/internal/content/series/{seriesId}/nav")
    Result<SeriesVO.SeriesNav> getPrevNextArticle(@PathVariable("seriesId") Long seriesId,
                                                  @RequestParam("articleId") Long articleId);

    /**
     * 文章所属系列ID
     *
     * @param articleId 文章ID
     * @return 系列ID
     */
    @GetMapping("/internal/content/series/article/{articleId}/id")
    Result<Long> getArticleSeriesId(@PathVariable("articleId") Long articleId);

    /**
     * 系列作者ID
     *
     * @param seriesId 系列ID
     * @return 作者ID
     */
    @GetMapping("/internal/content/series/{seriesId}/author-id")
    Result<Long> getSeriesAuthorId(@PathVariable("seriesId") Long seriesId);

    /**
     * 作者的系列精简列表
     *
     * @param authorId 作者ID
     * @return 系列精简列表
     */
    @GetMapping("/internal/content/series/author/{authorId}/briefs")
    Result<List<SeriesBriefDTO>> getSeriesBriefByAuthor(@PathVariable("authorId") Long authorId);

    /**
     * 创建系列
     *
     * @param param 创建参数
     * @return 系列精简信息
     */
    @PostMapping("/internal/content/series")
    Result<SeriesBriefDTO> createSeries(@RequestBody SeriesCreateParam param);

    /**
     * 把文章加入系列
     *
     * @param seriesId  系列ID
     * @param articleId 文章ID
     * @return 成功
     */
    @PostMapping("/internal/content/series/{seriesId}/articles/{articleId}")
    Result<Void> addArticle(@PathVariable("seriesId") Long seriesId,
                            @PathVariable("articleId") Long articleId);
}
