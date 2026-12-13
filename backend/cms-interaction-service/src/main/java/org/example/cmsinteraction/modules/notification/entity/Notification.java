package org.example.cmsinteraction.modules.notification.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
@TableName("cms_notification")
@Schema(description = "通知实体")
public class Notification {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** 关联文章ID（评论通知/点赞通知时使用，系统消息为NULL） */
    private Long articleId;

    private Integer type;       // 1系统消息 2评论回复 3文章点赞
    private String title;
    private String content;
    private Integer isRead;
    private Integer likeCount;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}

