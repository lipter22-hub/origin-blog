package org.example.cmsinteraction.modules.comment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评论点赞记录实体，记录用户点赞了哪条评论
 */
@Data
@TableName("cms_comment_like")
public class CommentLike {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 评论ID */
    private Long commentId;

    /** 用户ID */
    private Long userId;

    /** 点赞时间 */
    private LocalDateTime createTime;
}
