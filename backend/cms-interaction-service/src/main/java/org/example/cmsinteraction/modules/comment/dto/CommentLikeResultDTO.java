package org.example.cmsinteraction.modules.comment.dto;

import lombok.Data;

/**
 * 评论点赞切换结果
 *
 * <p>
 * {@code liked} 是切换<b>之后</b>的状态，{@code count} 是该评论当前的点赞总数。
 * 前端拿这两个值直接更新 UI，不用再查一次。
 * </p>
 */
@Data
public class CommentLikeResultDTO {

    /** 切换后的状态：true=已点赞，false=已取消 */
    private boolean liked;

    /** 该评论当前点赞总数 */
    private long count;

    /**
     * 构造
     *
     * @param liked 切换后的状态
     * @param count 点赞总数
     */
    public CommentLikeResultDTO(boolean liked, long count) {
        this.liked = liked;
        this.count = count;
    }
}
