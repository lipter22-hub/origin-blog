package org.example.cmsadmin.modules.user.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 用户主页资料（供 BFF 拼装用户主页）
 *
 * <h3>为什么单独一个 DTO</h3>
 * <p>
 * 改造前 {@code PublicUserController.buildProfile} 直接 {@code userMapper.selectById}
 * 拿整个 {@code User} 实体，然后一行行往 Map 里塞。那样有两个问题：
 * </p>
 * <ol>
 *   <li>BFF 知道了 {@code cms_user} 的全部字段（含 {@code password}）</li>
 *   <li>漏一个字段就静默少一个，多一个字段就静默多暴露一个</li>
 * </ol>
 *
 * <h3>⚠️ 已知的隐私问题（改造前就存在，本次未改变行为）</h3>
 * <p>
 * 这个 DTO 里的 {@code email / phone / gender / birthday / emailNotify}
 * 会随 {@code GET /public/user/profile/{id}} 返回给<b>任何访问者</b>。
 * 也就是说任意用户都能看到别人的邮箱和手机号 —— 这是原实现的既有问题，
 * 本次只做"Mapper → Service"的边界收口，<b>刻意没有改动字段集合</b>
 * （改字段会破坏前端"我的主页"页面的回显）。
 * </p>
 * <p>
 * 正确做法应该是拆成两个 DTO：公开资料（昵称/头像/简介）+ 本人资料（含邮箱手机），
 * 由控制器按"是否本人"选择。已记入 HANDOFF 待办。
 * </p>
 */
@Data
public class UserProfileDTO {

    /** 用户ID */
    private Long id;

    /** 登录名 */
    private String username;

    /** 昵称（可能为 null，展示时回退到 username） */
    private String nickname;

    /** 头像URL */
    private String avatar;

    /** 个人简介 */
    private String remark;

    /** 邮箱（⚠️ 见类注释的隐私说明） */
    private String email;

    /** 是否接收邮件通知：1=接收（可能为 null） */
    private Integer emailNotify;

    /** 手机号（⚠️ 见类注释的隐私说明） */
    private String phone;

    /** 性别 */
    private Integer gender;

    /** 生日（DDL 里是 date 类型，所以用 LocalDate） */
    private LocalDate birthday;

    /** 注册时间 */
    private LocalDateTime createTime;
}
