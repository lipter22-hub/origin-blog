package org.example.cmsinteraction.modules.user.dto;

import lombok.Data;

/**
 * 用户的「邮件通知画像」（仅供邮件发送场景）
 *
 * <h3>为什么单独一个 DTO，而不是塞进 UserBriefDTO</h3>
 * <p>
 * 邮件的发送前置条件是三件事：有邮箱、邮箱格式有效、用户没有关闭邮件通知
 * （{@code email_notify != 0}）。这三条都是 <b>用户模块的规则</b>，
 * 通知模块不该自己判断。
 * </p>
 * <p>
 * 但也正因为 {@code email} 属于敏感信息，只应该给真正要发信的那个模块看。
 * 所以展示用的 {@link UserBriefDTO} 里<b>没有</b> email 字段，
 * 需要发信时用本 DTO。
 * </p>
 * <p>
 * ⚠️ 进一步的设计（等阶段 3 拆服务时再做）：把这个判断整体收口成
 * {@code UserService.isEmailNotifiable(userId)}，连 email 本身都不必传出去。
 * 现在保留 email 是因为限流逻辑 {@code emailService.checkSendLimit(email)}
 * 需要用它做 key。
 * </p>
 */
@Data
public class UserEmailProfileDTO {

    /** 用户ID */
    private Long id;

    /** 接收邮箱 */
    private String email;

    /** 邮件通知开关：0=关闭 1=开启（null 视为开启） */
    private Integer emailNotify;

    /** 昵称（邮件正文里称呼用户） */
    private String nickname;

    /** 用户名（昵称缺失时兜底） */
    private String username;
}
