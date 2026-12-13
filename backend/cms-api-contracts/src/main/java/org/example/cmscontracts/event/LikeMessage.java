package org.example.cmscontracts.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 点赞/取消点赞事件（Step 2b-2：从文章模块移到公共契约）
 *
 * <h3>为什么放在 contracts</h3>
 * <p>
 * 发布方是内容域（文章点赞），消费方是交互域（通知）。
 * 按团队规则：<b>跨模块的消息体必须放公共模块</b>，放在消费方包里会让依赖成环。
 * 原位置 {@code modules.article.dto.LikeMessage} 是"内容域生产、交互域消费"，
 * 消费者搬家到通知模块后，消息体也必须一起搬出去。
 * </p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LikeMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long articleId;
    private Long likerUserId;
    private String likerNickname;
    private Long authorUserId;
    private String articleTitle;

    /** 是否取消点赞（true=取消，false=点赞） */
    private boolean isUnlike;
}
