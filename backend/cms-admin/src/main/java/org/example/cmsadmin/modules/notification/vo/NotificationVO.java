package org.example.cmsadmin.modules.notification.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通知视图对象（BFF 响应模型）。
 *
 * <p>4.3-C 起通知实体与读写逻辑归 interaction-service，主站只保留本 VO
 * 作为 BFF/Feign 的响应结构（字段与 {@code cms_notification} 一致）。</p>
 */
@Data
public class NotificationVO {

    /** 通知 ID */
    private Long id;

    /** 接收用户 ID */
    private Long userId;

    /** 关联文章 ID */
    private Long articleId;

    /** 通知类型：1 系统 2 评论回复 3 点赞 4 下架 5 禁用评论 6 删除评论 7 关注 */
    private Integer type;

    /** 标题 */
    private String title;

    /** 内容 */
    private String content;

    /** 是否已读：0 未读 1 已读 */
    private Integer isRead;

    /** 点赞数（type=3 时聚合） */
    private Integer likeCount;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
