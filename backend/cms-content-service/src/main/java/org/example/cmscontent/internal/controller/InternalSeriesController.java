package org.example.cmscontent.internal.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontent.modules.series.dto.SeriesBriefDTO;
import org.example.cmscontent.modules.series.dto.SeriesCreateParam;
import org.example.cmscontent.modules.series.service.SeriesService;
import org.example.cmscontent.modules.series.vo.SeriesVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 内容域内部系列接口（3F-1）：供 admin BFF 的 /public/series 相关接口调用
 *
 * <p>系列在 3D-3 已迁入内容域，与文章同库同服务，这里直接复用 {@link SeriesService}。</p>
 */
@RestController
@RequestMapping("/internal/content/series")
@RequiredArgsConstructor
public class InternalSeriesController {

    private final SeriesService seriesService;

    /**
     * 作者的全部系列
     *
     * @param authorId 作者ID
     * @return 系列列表
     */
    @GetMapping("/author/{authorId}")
    public Result<List<SeriesVO>> getAuthorSeries(@PathVariable Long authorId) {
        return Result.success(seriesService.getAuthorSeries(authorId));
    }

    /**
     * 系列详情（含目录）
     *
     * @param seriesId 系列ID
     * @return 系列详情
     */
    @GetMapping("/{seriesId}")
    public Result<SeriesVO> getSeriesDetail(@PathVariable Long seriesId) {
        return Result.success(seriesService.getSeriesDetail(seriesId));
    }

    /**
     * 系列内上一篇/下一篇导航
     *
     * @param seriesId  系列ID
     * @param articleId 当前文章ID
     * @return 导航
     */
    @GetMapping("/{seriesId}/nav")
    public Result<SeriesVO.SeriesNav> getPrevNextArticle(@PathVariable Long seriesId,
                                                         @RequestParam Long articleId) {
        return Result.success(seriesService.getPrevNextArticle(seriesId, articleId));
    }

    /**
     * 文章所属系列ID
     *
     * @param articleId 文章ID
     * @return 系列ID（不属于任何系列时为 null）
     */
    @GetMapping("/article/{articleId}/id")
    public Result<Long> getArticleSeriesId(@PathVariable Long articleId) {
        return Result.success(seriesService.getArticleSeriesId(articleId));
    }

    /**
     * 系列作者ID
     *
     * @param seriesId 系列ID
     * @return 作者ID
     */
    @GetMapping("/{seriesId}/author-id")
    public Result<Long> getSeriesAuthorId(@PathVariable Long seriesId) {
        return Result.success(seriesService.getSeriesAuthorId(seriesId));
    }

    /**
     * 作者的系列精简列表（写文章页选择系列用）
     *
     * @param authorId 作者ID
     * @return 系列精简列表
     */
    @GetMapping("/author/{authorId}/briefs")
    public Result<List<SeriesBriefDTO>> getSeriesBriefByAuthor(@PathVariable Long authorId) {
        return Result.success(seriesService.getSeriesBriefByAuthor(authorId));
    }

    /**
     * 创建系列（authorId 由 BFF 从登录态填入 param）
     *
     * @param param 创建参数
     * @return 系列精简信息
     */
    @PostMapping
    public Result<SeriesBriefDTO> createSeries(@RequestBody SeriesCreateParam param) {
        return Result.success(seriesService.createSeries(param));
    }

    /**
     * 把文章加入系列
     *
     * @param seriesId  系列ID
     * @param articleId 文章ID
     * @return 成功
     */
    @PostMapping("/{seriesId}/articles/{articleId}")
    public Result<Void> addArticle(@PathVariable Long seriesId, @PathVariable Long articleId) {
        seriesService.addArticle(seriesId, articleId);
        return Result.success(null);
    }
}
