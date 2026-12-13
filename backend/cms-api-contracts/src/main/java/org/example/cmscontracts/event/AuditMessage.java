package org.example.cmscontracts.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 审计通知消息体（跨服务 MQ 契约）
 *
 * <h3>用途</h3>
 * <p>
 * 审核员执行"文章下架 / 评论禁用 / 评论删除"时，业务域把本消息发到
 * {@code audit.exchange / audit}，由审计/通知消费方（当前在主站）创建对应
 * {@code cms_notification}（type=4 文章下架 / 5 评论禁用 / 6 评论删除）。
 * </p>
 *
 * <h3>为什么放在 cms-api-contracts</h3>
 * <p>
 * 这是<b>跨服务消息体</b>：Step 3 之后内容域（文章下架）和主站（评论禁用/删除）
 * 都要发送它。若各服务各自维护一份字段相同的类，后续加字段必然漂移；
 * 放到公共契约模块保证"唯一真相源"（CLAUDE 规则 35 的约定）。
 * </p>
 *
 * <p>
 * 注：当前 MQ 监听容器用 {@code Jackson2JsonMessageConverter}（默认
 * {@code TypePrecedence.INFERRED}），按监听方法参数类型反序列化 —— 类名本身
 * 不是硬依赖；但契约模块化仍是防漂移的正确做法。
 * </p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuditMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 通知类型：4=文章下架，5=评论禁用，6=评论删除 */
    private Integer type;

    /** 被通知的用户ID（文章作者 / 评论发布者） */
    private Long targetUserId;

    /** 关联文章ID（前端点击通知可跳转到文章） */
    private Long articleId;

    /** 文章标题（用于通知内容展示） */
    private String articleTitle;

    /** 操作原因（审核员填写的审核理由） */
    private String reason;

    /** 审核员昵称（用于通知内容展示：谁执行了操作） */
    private String auditorNickname;
}
