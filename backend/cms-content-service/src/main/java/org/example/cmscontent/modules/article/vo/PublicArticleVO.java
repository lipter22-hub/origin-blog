package org.example.cmscontent.modules.article.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户端文章视图对象
 * <p>
 * 仅包含前端展示所需的字段，不暴露管理端字段（如 auditorId、userTop、deleted 等），
 * 确保公开 API 的安全性
 * </p>
 */
@Data
public class PublicArticleVO {
    /** 文章ID */
    private Long id;
    /** 文章标题 */
    private String title;
    /** 文章摘要 */
    private String summary;
    /** 是否AI生成摘要：1=是 0=否 */
    private Integer summaryAi;
    /** 文章正文（仅详情页返回） */
    private String content;
    /** Markdown 原文（仅编辑文章时返回，供 Write 页面判断编辑模式） */
    private String contentMarkdown;
    /** 封面图URL */
    private String cover;
    /** 分类ID */
    private Long categoryId;
    /** 分类名称（关联查询） */
    private String categoryName;
    /** 作者ID */
    private Long authorId;
    /** 作者昵称 */
    private String authorName;
    /** 作者头像URL */
    private String authorAvatar;
    /** 阅读量 */
    private Integer views;
    /** 点赞数 */
    private Integer likes;
    /** 收藏数 */
    private Integer favorites;
    /** 是否置顶：0-否 1-是 */
    private Integer isTop;
    /** 发布时间 */
    private LocalDateTime publishTime;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 更新时间 */
    private LocalDateTime updateTime;
    /** 当前用户是否已点赞（登录用户才有意义） */
    private Boolean liked;
    /** 当前用户是否已收藏（登录用户才有意义） */
    private Boolean favorited;
    /** 评论总数（用于首页卡片展示） */
    private Integer commentCount;
    /** 标签名称列表（用于文章卡片标签徽章展示） */
    private List<String> tags;
    /** 标签ID列表（用于编辑文章时回显已选标签） */
    private List<Long> tagIds;
}