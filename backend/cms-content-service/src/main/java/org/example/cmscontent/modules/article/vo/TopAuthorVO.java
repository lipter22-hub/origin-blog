package org.example.cmscontent.modules.article.vo;

import lombok.Data;

/**
 * 活跃作者排行视图对象
 * <p>
 * 用于用户端右侧"作者榜"展示，按发表文章数降序排列 Top 10 活跃作者
 * </p>
 */
@Data
public class TopAuthorVO {
    /** 用户ID */
    private Long id;
    /** 用户昵称 */
    private String nickname;
    /** 头像URL */
    private String avatar;
    /** 发表文章数（仅统计已发布状态） */
    private Integer articleCount;
}
