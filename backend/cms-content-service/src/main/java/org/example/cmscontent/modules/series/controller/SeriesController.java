package org.example.cmscontent.modules.series.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontent.modules.series.dto.SeriesBriefDTO;
import org.example.cmscontent.modules.series.dto.SeriesCreateParam;
import org.example.cmscontent.modules.series.dto.SeriesQueryParam;
import org.example.cmscontent.modules.series.entity.Series;
import org.example.cmscontent.modules.series.service.SeriesService;
import org.example.cmscontent.modules.series.vo.SeriesVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 系列管理 Controller（管理端）
 * <p>
 * 提供系列的 CRUD 和文章归属管理接口，admin 角色可访问
 * </p>
 */
@RestController
@RequestMapping("/series")
@RequiredArgsConstructor
public class SeriesController {

    private final SeriesService seriesService;

    /**
     * 分页查询系列列表
     */
    @GetMapping("/page")
    public Result<PageResult<SeriesVO>> page(SeriesQueryParam param) {
        PageResult<SeriesVO> page = seriesService.pageSeries(param);
        return Result.success(page);
    }

    /**
     * 获取系列详情（含文章列表）
     */
    @GetMapping("/{id}")
    public Result<SeriesVO> detail(@PathVariable Long id) {
        SeriesVO vo = seriesService.getSeriesDetail(id);
        return Result.success(vo);
    }

    /**
     * 创建系列
     */
    @PostMapping
    public Result<SeriesBriefDTO> create(@RequestBody SeriesCreateParam param) {
        // 阶段 1.5：入参改成 DTO（客户端只能决定 title/description/cover/sort）
        return Result.success(seriesService.createSeries(param));
    }

    /**
     * 更新系列
     */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody Series series) {
        series.setId(id);
        seriesService.updateSeries(series);
        return Result.success();
    }

    /**
     * 删除系列（逻辑删除）
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        seriesService.deleteSeries(id);
        return Result.success();
    }

    /**
     * 将文章添加到系列
     */
    @PostMapping("/{seriesId}/articles/{articleId}")
    public Result<Void> addArticle(@PathVariable Long seriesId, @PathVariable Long articleId) {
        seriesService.addArticle(seriesId, articleId);
        return Result.success();
    }

    /**
     * 从系列中移除文章
     */
    @DeleteMapping("/{seriesId}/articles/{articleId}")
    public Result<Void> removeArticle(@PathVariable Long seriesId, @PathVariable Long articleId) {
        seriesService.removeArticle(seriesId, articleId);
        return Result.success();
    }

    /**
     * 重排序系列中的文章
     * <p>
     * 请求体为按新顺序排列的文章ID数组
     * </p>
     */
    @PutMapping("/{seriesId}/articles/reorder")
    public Result<Void> reorderArticles(@PathVariable Long seriesId, @RequestBody List<Long> articleIds) {
        seriesService.reorderArticles(seriesId, articleIds);
        return Result.success();
    }
}
