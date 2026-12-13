package org.example.cmscontent.modules.article.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文章收藏记录实体，记录用户收藏了哪篇文章
 */
@Data
@TableName("cms_article_favorite")
public class ArticleFavorite {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 文章ID */
    private Long articleId;

    /** 用户ID */
    private Long userId;

    /** 收藏时间 */
    private LocalDateTime createTime;
}