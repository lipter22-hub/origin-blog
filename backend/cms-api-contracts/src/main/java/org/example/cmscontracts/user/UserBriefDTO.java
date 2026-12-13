package org.example.cmscontracts.user;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 用户精简信息（跨服务契约，Step 2b-5）
 *
 * <h3>为什么放 contracts</h3>
 * <p>
 * 内容域/交互域需要批量取"用户昵称/头像"来做展示或快照刷新。
 * 这是跨服务 DTO，必须放公共契约模块，否则消费方会反向依赖提供方的模块。
 * </p>
 *
 * <h3>刻意不包含的字段</h3>
 * <p>
 * email / phone / password / lastLoginIp 等敏感信息不进来 —— 内部调用也遵循最小暴露原则。
 * </p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserBriefDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private Long id;

    /** 登录名（昵称缺失时的回退显示名） */
    private String username;

    /** 昵称 */
    private String nickname;

    /** 头像 URL */
    private String avatar;
}
