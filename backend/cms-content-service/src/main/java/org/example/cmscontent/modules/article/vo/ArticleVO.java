package org.example.cmscontent.modules.article.vo;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ArticleVO {
    private Long id;
    private String title;
    private String summary;
    private String content;
    private String cover;
    private Long categoryId;
    private String categoryName;   // 分类名称
    private Long authorId;
    private String authorName;     // 作者昵称或用户名
    private Integer views;
    private Integer likes;
    /** 收藏数 */
    private Integer favorites;
    private Integer isTop;
    private Integer status;
    private Integer userTop;  // 0未置顶 1置顶   用户自己的文章置顶情况
    private LocalDateTime publishTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
