package org.example.cmsinteraction.modules.user.dto;

import lombok.Data;

/**
 * 用户精简信息（供其他模块做展示用）
 *
 * <h3>为什么需要它，而不是让别的模块直接用 User 实体</h3>
 * <p>
 * 评论模块要显示"评论者昵称 + 头像"，系列模块要显示"作者名 + 头像"，
 * 关注模块要显示"关注者昵称"。以前它们直接 {@code import} {@code User} 实体自己查表，
 * 后果是：
 * </p>
 * <ul>
 *   <li>{@code User} 里带着 {@code password}（BCrypt 密文）、{@code email}、
 *       {@code phone}、{@code lastLoginIp} 等敏感字段 —— 谁 import 了实体，
 *       谁就有机会把这些字段带出去（比如不小心序列化进响应）</li>
 *   <li>用户表加字段会牵连所有使用方</li>
 *   <li>拆服务后 {@code User} 实体不在其他服务的 classpath 里，代码会全部失效</li>
 * </ul>
 *
 * <h3>刻意不含的字段</h3>
 * <p>
 * {@code email / emailNotify} 没有放进来 —— 只有发邮件的场景需要，
 * 那个场景单独用 {@link UserEmailProfileDTO}。
 * 把敏感字段和展示字段混在一个 DTO 里，等于让所有调用方都能拿到 email。
 * </p>
 */
@Data
public class UserBriefDTO {

    /** 用户ID */
    private Long id;

    /** 用户名（昵称缺失时的兜底显示） */
    private String username;

    /** 昵称 */
    private String nickname;

    /** 头像URL */
    private String avatar;
}
