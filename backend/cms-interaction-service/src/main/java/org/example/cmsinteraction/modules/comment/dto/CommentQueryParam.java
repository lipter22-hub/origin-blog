package org.example.cmsinteraction.modules.comment.dto;

import lombok.Data;

/**
 * 评论分页查询参数
 * <p>
 * 用于管理端分页列表查询，支持按关键词（内容/用户昵称）、文章ID、状态筛选
 * </p>
 */
@Data
public class CommentQueryParam {

    /** 当前页码，默认第1页 */
    private Integer pageNum = 1;

    /** 每页条数，默认10条 */
    private Integer pageSize = 10;

    /** 关键词（模糊匹配评论内容或用户昵称） */
    private String keyword;

    /** 文章ID（可选，按文章筛选评论） */
    private Long articleId;

    /** 评论状态（可选）：0-禁用，1-正常 */
    private Integer status;
}