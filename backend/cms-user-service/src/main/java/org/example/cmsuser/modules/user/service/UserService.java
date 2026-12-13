package org.example.cmsuser.modules.user.service;

import org.example.cmsadmin.common.result.PageResult;
import jakarta.validation.Valid;
import org.example.cmsuser.modules.user.dto.PublicRegisterDTO;
import org.example.cmsuser.modules.user.dto.RegisterDTO;
import org.example.cmsuser.modules.user.dto.UserBriefDTO;
import org.example.cmsuser.modules.user.dto.UserEmailProfileDTO;
import org.example.cmsuser.modules.user.dto.UserProfileDTO;
import org.example.cmsuser.modules.user.dto.UserProfileUpdateDto;
import org.example.cmsuser.modules.user.dto.UserQueryParam;
import org.example.cmsuser.modules.user.entity.User;
import org.example.cmsuser.modules.user.vo.UserVO;

import java.util.Collection;
import java.util.List;
import java.util.Map;


public interface UserService{

    /**
     * 分页获取用户列表
     *
     * @return
     */

    PageResult<UserVO> pageUserVO(int pageNum, int pageSize, UserQueryParam param);


    /**
     * 根据用户名查询
     *
     * @param username
     * @return
     */
    User getByUsername(String username);

    /**
     * 更新用户
     *
     * @param user
     */
    void updateUser(User user);

    /**
     * 新增用户
     *
     * @param user
     */
    void addUser(User user);

    /**
     * 删除用户
     *
     * @param id
     */
    void deleteUser(Integer id);

    /**
     * 个人中心/更新当前用户信息
     *
     * @param updateDto
     */
    void updateCurrentUserProfile(UserProfileUpdateDto updateDto);

    /**
     * 个人中心/更新当前用户密码
     *
     * @param oldPassword
     * @param newPassword
     */
    void updateCurrentUserPassword(String oldPassword, String newPassword);

    /**
     * 通过邮箱修改密码
     *
     * @param email
     * @param newPassword
     * @return
     */
    boolean updatePasswordByEmail(String email, String newPassword);


    /**
     * 用户端公开注册（需邮箱验证码，校验在 Controller 层完成）
     * <p>
     * 注册后角色自动设为 user（roleId=3），仅可登录用户端。
     * 支持一次性填写 username、password、email、nickname、phone、gender、birthday、remark、avatar
     * </p>
     *
     * @param dto 注册信息（username、password、email、captchaCode 必填，其余选填）
     */
    void registerPublicUser(@Valid PublicRegisterDTO dto);

    /**
     * 注册（管理端，需验证码）
     *
     * @param dto
     */
    void register(@Valid RegisterDTO dto);


    /**
     *  判断邮箱是否已经注册
     * @return boolean
     */
    boolean getByEmail(String email);

    /**
     * 分页查询用户ID（供其他模块遍历全站用户，如表驱动的方式推送公告）
     *
     * <p>取代原来公告模块直接调 {@code userMapper.selectUserIdsPage(offset, pageSize)}。
     * 只返回 ID、不返回实体，避免把整个 User 关联出去；
     * 排序固定为按 id 升序，保证分页遍历不会漏人也不会重复。</p>
     *
     * @param offset 起始偏移量（从 0 开始）
     * @param size   每页条数
     * @return 用户ID列表；没有更多数据时返回空列表（不返回 null）
     */
    List<Long> listUserIds(int offset, int size);

    // ==================================================================
    // 以下是「供其他模块调用」的接口（阶段 1.3b 新增）
    //
    // 背景：评论、关注、系列、邮件通知四个模块以前直接 import UserMapper 查
    // cms_user 表。User 实体里带 password / email / phone / lastLoginIp，
    // 谁 import 了实体，谁就有机会把敏感字段带出去。
    // 现在统一走下面三个窄接口，各拿所需、互不多给。
    // ==================================================================

    /**
     * 批量查询用户精简信息（供列表类场景填充昵称/头像，避免 N+1）
     *
     * @param userIds 用户ID集合，允许为空
     * @return 用户ID → 精简信息；入参为空时返回空 Map（不返回 null），
     *         查不到的 ID 不会出现在 Map 里（调用方用 getOrDefault 兜底）
     */
    Map<Long, UserBriefDTO> getUserBriefs(Collection<Long> userIds);

    /**
     * 查询单个用户精简信息（供"取个昵称/头像"的单点场景）
     *
     * @param userId 用户ID
     * @return 精简信息；用户不存在（含逻辑删除）时返回 null
     */
    UserBriefDTO getUserBrief(Long userId);

    /**
     * 查询用户的邮件通知画像（有邮箱、开关状态、用于称呼的昵称）
     *
     * <p>只给真正要发邮件的模块用（当前是通知模块的 {@code EmailConsumer}）。
     * 因为 {@code email} 是敏感信息，刻意不放进 {@link UserBriefDTO}。</p>
     *
     * @param userId 用户ID
     * @return 邮件画像；用户不存在时返回 null
     */
    UserEmailProfileDTO getEmailProfile(Long userId);
    /**
     * 查询用户主页资料（供 BFF 拼装用户主页 / 个人中心）
     *
     * <p>
     * 阶段 1.10：取代 {@code PublicUserController} 直接
     * {@code userMapper.selectById} 拿整个 {@code User} 实体的做法。
     * 返回的字段集合与原实现完全一致（保证前端不改），
     * 但<b>不含 password</b>。
     * </p>
     *
     * <p>
     * ⚠️ 见 {@link UserProfileDTO} 类注释：这个 DTO 含 email/phone，
     * 而当前端点是公开的。这是既有问题，本次未改变行为。
     * </p>
     *
     * @param userId 用户ID
     * @return 主页资料；用户不存在（含已删除）时返回 null
     */
    UserProfileDTO getPublicProfile(Long userId);
    /**
     * 记录一次登录（时间 + IP）
     *
     * <p>
     * 阶段 1.5：取代登录接口里的
     * {@code user.setLastLoginTime(...); user.setLastLoginIp(...); userService.updateById(user);}
     * —— 那三行让 auth/api 模块知道了 {@code cms_user} 有哪两个字段。
     * </p>
     *
     * <p>注意：这里用 username 而不是 userId 定位，与登录流程一致（登录时手里只有用户名）。</p>
     *
     * @param username 用户名
     * @param clientIp 客户端 IP
     */
    void recordLogin(String username, String clientIp);

    /**
     * 全站用户总数（逻辑删除已排除；供仪表盘统计）
     *
     * @return 用户数
     */
    long countAll();

    /**
     * 按用户 ID 更新资料（内部接口用，避免依赖 SecurityContext）
     *
     * @param userId    用户 ID
     * @param updateDto 可更新字段（昵称/邮箱/手机/性别/生日/备注/头像/邮件通知开关）
     */
    void updateProfileByUserId(Long userId, UserProfileUpdateDto updateDto);

    /**
     * 按用户 ID 修改密码（内部接口用，避免依赖 SecurityContext）
     *
     * @param userId      用户 ID
     * @param oldPassword 原密码
     * @param newPassword 新密码
     */
    void updatePasswordByUserId(Long userId, String oldPassword, String newPassword);
}
