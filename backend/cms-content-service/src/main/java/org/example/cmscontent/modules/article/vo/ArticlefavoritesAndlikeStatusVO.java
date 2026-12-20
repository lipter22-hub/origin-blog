package org.example.cmscontent.modules.article.vo;

import lombok.Data;

@Data
public class ArticlefavoritesAndlikeStatusVO {

    // 是否点赞
    private boolean liked;
    // 是否收藏
    private boolean favorited;
}
