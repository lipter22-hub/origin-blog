package org.example.cmscontent.modules.article.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 用户端文章查询参数
 * <p>
 * 用于首页文章列表分页、分类筛选、关键词搜索等场景，
 * 与管理端 ArticleQueryParam 的区别是不暴露 status/authorName 等管理字段
 * </p>
 */
@Data
public class PublicArticleQueryParam {
    /** 当前页码，默认第1页 */
    @NotNull(message = "页码不能为空")
    @Min(value = 1, message = "页码最小为 1")
    @Max(value = 10000, message = "页码最大为 10000")
    private Integer pageNum = 1;
    /** 每页条数，默认10条 */
    @NotNull(message = "每页条数不能为空")
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 100, message = "每页条数最大为 100")
    private Integer pageSize = 10;
    /** 搜索关键词（模糊匹配标题和摘要） */
    private String keyword;
    /** 分类ID筛选（可选，用于分类页） */
    private Long categoryId;

    /**
     * 排序方式：recommend（推荐，默认置顶优先+时间）、latest（最新发布）、hot（按阅读量降序）
     *
     * <p>
     * followed（关注作者的文章，需登录）属于 <b>API/BFF 层语义</b>：
     * 由控制层读关注关系后，翻译成 {@code authorIds} 过滤 + {@code latest} 排序再调用内容域。
     * 内容域本身只接受 recommend / latest / hot，不知道"关注"这个概念
     * （见 ArticleService#pagePublicArticles(PublicArticleQueryParam, java.util.List)）。
     * </p>
     */
    private String orderBy = "recommend";
}
