package org.example.cmsinteraction.modules.comment.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 评论视图对象（返回给前端的评论数据）
 * <p>
 * 包含评论基本信息 + 用户昵称/头像 + 子评论列表（children），
 * 用于前端渲染嵌套评论树
 * </p>
 */
@Data
@Schema(description = "评论视图对象")
public class CommentVO {

    /** 评论ID */
    private Long id;

    /** 所属文章ID */
    private Long articleId;

    /** 所属文章标题（管理端分页列表展示用） */
    private String articleTitle;

    /** 评论用户ID */
    private Long userId;

    /** 评论用户昵称（从 cms_user 表关联查询） */
    private String userNickname;

    /** 评论用户头像URL（从 cms_user 表关联查询） */
    private String userAvatar;

    /** 父评论ID，NULL 表示一级评论 */
    private Long parentId;

    /** 被回复的用户ID（仅在回复时存在） */
    private Long replyToUserId;

    /** 被回复的用户昵称（用于展示"@某某"） */
    private String replyToUserNickname;

    /** 评论内容 */
    private String content;

    /** 状态：0-禁用，1-正常 */
    private Integer status;

    /** AI 情感分析：0=中性 1=正面 2=负面 */
    private Integer sentiment;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    /** 子回复列表（嵌套结构，一级评论的 children 包含所有回复） */
    private List<CommentVO> children;
}