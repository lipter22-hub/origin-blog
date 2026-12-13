package org.example.cmsadmin.modules.api.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.integration.content.ContentGateway;
import org.example.cmsadmin.modules.series.dto.SeriesBriefDTO;
import org.example.cmsadmin.modules.series.dto.SeriesCreateParam;
import org.example.cmsadmin.modules.series.vo.SeriesVO;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 用户端系列公开 API
 * <p>
 * 提供作者系列列表、系列详情、文章导航等接口，无需登录即可查看
 * </p>
 */
@RestController
@RequestMapping("/public/series")
@RequiredArgsConstructor
public class PublicSeriesController {

    /** 3F-3：内容域调用适配层 */
    private final ContentGateway contentGateway;

    /**
     * 获取指定作者的系列列表（Write 页面选择系列用）
     *
     * @param authorId 作者ID
     * @return 系列列表
     */
    @GetMapping("/author/{authorId}")
    public Result<List<SeriesVO>> authorSeries(@PathVariable Long authorId) {
        List<SeriesVO> list = contentGateway.getAuthorSeries(authorId);
        return Result.success(list);
    }

    /**
     * 获取系列详情（含文章列表）
     *
     * @param seriesId 系列ID
     * @return 系列信息 + 文章简要列表
     */
    @GetMapping("/{seriesId}")
    public Result<SeriesVO> detail(@PathVariable Long seriesId) {
        SeriesVO vo = contentGateway.getSeriesDetail(seriesId);
        return Result.success(vo);
    }

    /**
     * 获取系列中某篇文章的上一篇/下一篇导航信息
     *
     * @param seriesId  系列ID
     * @param articleId 当前文章ID
     * @return 导航信息（prev/next/articleCount 等）
     */
    @GetMapping("/{seriesId}/nav")
    public Result<SeriesVO.SeriesNav> nav(
            @PathVariable Long seriesId,
            @RequestParam Long articleId) {
        SeriesVO.SeriesNav nav = contentGateway.getPrevNextArticle(seriesId, articleId);
        return Result.success(nav);
    }

    /**
     * 获取文章所属的系列（用于判断文章详情页是否展示系列导航）
     *
     * @param articleId 文章ID
     * @return { seriesId, seriesTitle } 或 null
     */
    @GetMapping("/article/{articleId}")
    public Result<SeriesVO> articleSeries(@PathVariable Long articleId) {
        Long seriesId = contentGateway.getArticleSeriesId(articleId);
        if (seriesId == null) {
            return Result.success(null);
        }
        SeriesVO vo = contentGateway.getSeriesDetail(seriesId);
        return Result.success(vo);
    }

    /**
     * 创建系列（Write 页面快捷创建，需登录）
     * <p>
     * 从当前登录用户获取 authorId，仅需传 title 和可选的 description/cover
     * </p>
     *
     * @param series 系列信息（title 必填）
     * @return 创建成功的系列 ID
     */
    @PostMapping
    public Result<java.util.Map<String, Object>> createSeries(@RequestBody SeriesCreateParam param) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            throw new BusinessException(401, "请先登录");
        }
        UserPrincipal currentUser = (UserPrincipal) authentication.getPrincipal();
        // 作者ID 由登录态填入，客户端传什么都不算
        param.setAuthorId(currentUser.getId());
        SeriesBriefDTO created = contentGateway.createSeries(param);

        java.util.Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("id", created.getId());
        result.put("title", created.getTitle());
        return Result.success(result);
    }

    /**
     * 将文章添加到系列（需 JWT 登录，仅系列作者可操作）
     * <p>
     * 发布文章后由前端调用，将文章归入选定系列
     * </p>
     *
     * @param seriesId  系列ID
     * @param articleId 文章ID
     * @return 操作结果
     */
    @PostMapping("/{seriesId}/articles/{articleId}")
    public Result<Void> addArticle(@PathVariable Long seriesId, @PathVariable Long articleId) {
        // 验证登录
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            throw new BusinessException(401, "请先登录");
        }
        UserPrincipal currentUser = (UserPrincipal) authentication.getPrincipal();

        // 验证是否系列作者（阶段 1.5：只查 author_id，不把整行系列交出去）
        Long ownerId = contentGateway.getSeriesAuthorId(seriesId);
        if (ownerId == null || !ownerId.equals(currentUser.getId())) {
            throw new BusinessException("只能将文章加入自己的系列");
        }

        contentGateway.addArticleToSeries(seriesId, articleId);
        return Result.success();
    }
}
