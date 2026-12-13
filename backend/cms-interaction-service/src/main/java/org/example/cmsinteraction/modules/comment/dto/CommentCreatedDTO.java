package org.example.cmsinteraction.modules.comment.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 创建评论后的返回结果
 *
 * <h3>为什么不再返回 {@code Comment} 实体</h3>
 * <p>
 * 改造前 {@code createComment} 返回 {@code Result<Comment>}，前端会收到 12 个字段，
 * 包括 {@code aiRisk / sentiment / deleted / auditorId} 这些**内部状态**。
 * </p>
 * <p>
 * 已核对前端（cms-web/src/views/Article/detail.vue、CommentItem.vue，
 * cms-frontend/src/views/article/detail.vue、CommentItem.vue）：
 * 发完评论后只看 {@code res.code === 200}，然后重新拉评论列表，
 * **没有使用返回体的任何字段**。所以这里给最小的几个字段即可。
 * </p>
 */
@Data
public class CommentCreatedDTO {

    /** 新评论ID */
    private Long id;

    /** 所属文章ID */
    private Long articleId;

    /** 父评论ID（回复时非 null；注意服务端会把三层扁平化到两层，所以可能被改写） */
    private Long parentId;

    /** 状态：1=正常 */
    private Integer status;

    /** 创建时间 */
    private LocalDateTime createTime;
}
