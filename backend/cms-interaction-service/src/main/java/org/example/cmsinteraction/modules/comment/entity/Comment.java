package org.example.cmsinteraction.modules.comment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 评论实体类，映射 cms_comment 表
 * <p>
 * 支持嵌套评论结构：parent_id 为 NULL 表示一级评论（根评论），
 * 非 NULL 表示该评论是对某条评论的回复（子评论）
 * </p>
 */
@Data
@TableName("cms_comment")
@Schema(description = "评论实体")
public class Comment {

    /** 主键ID，自增 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属文章ID */
    private Long articleId;

    /** 评论用户ID */
    private Long userId;

    /** 父评论ID，NULL 表示一级评论，非 NULL 表示回复 */
    private Long parentId;

    /** 被回复的用户ID（仅在回复时使用，方便通知和展示 @某用户） */
    private Long replyToUserId;

    /** 评论内容（富文本存储，最长 65535 字符） */
    private String content;

    /** AI 审核风险等级：LOW/MEDIUM/HIGH（异步 AI 审核后写入，NULL 表示未审核） */
    private String aiRisk;

    /** AI 情感分析：0=中性 1=正面 2=负面（异步 AI 分析后写入，NULL=未分析） */
    private Integer sentiment;

    /** 状态：0-禁用（不显示），1-正常 */
    private Integer status;

    /** 创建时间，自动填充 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    /** 逻辑删除标记：0-未删除，1-已删除（MyBatis-Plus @TableLogic 自动过滤） */
    @TableLogic
    private Integer deleted;

    /** 最后操作的审核员ID，NULL=未被审核干预 */
    private Long auditorId;
}