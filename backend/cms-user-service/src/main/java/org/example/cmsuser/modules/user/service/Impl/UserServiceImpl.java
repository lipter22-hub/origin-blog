package org.example.cmsuser.modules.user.service.Impl;

import org.example.cmsadmin.common.result.PageResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsuser.integration.interaction.FollowCountClient;
import org.example.cmsuser.integration.interaction.FollowCountDTO;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsuser.common.config.RabbitMQConfig;
import org.example.cmscontracts.event.UserProfileChangedEvent;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.example.cmsuser.modules.user.dto.PublicRegisterDTO;
import org.example.cmsuser.modules.user.dto.RegisterDTO;
import org.example.cmsuser.modules.user.dto.UserBriefDTO;
import org.example.cmsuser.modules.user.dto.UserEmailProfileDTO;
import org.example.cmsuser.modules.user.dto.UserProfileDTO;
import org.example.cmsuser.modules.user.dto.UserProfileUpdateDto;
import org.example.cmsuser.modules.user.dto.UserQueryParam;
import org.example.cmsuser.modules.user.entity.User;
import org.example.cmsuser.modules.user.mapper.UserMapper;
import org.example.cmsuser.modules.user.service.UserService;
import org.example.cmsuser.modules.user.vo.UserVO;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    /**
     * 发 MQ 用：用户资料（昵称/头像）变更后发事件，文章模块消费者刷新作者快照。
     * <p>为什么用事件而不是直接调 ArticleService：用户域直接依赖内容域会造成
     * user → article 的模块循环依赖，两个域将无法单独拆分（ArchUnit 会报错）。</p>
     */
    private final RabbitTemplate rabbitTemplate;

    /** 交互域批量关注数（阶段 4.6：用户列表不再跨域读 cms_user_follow） */
    private final FollowCountClient followCountClient;


    /**
     * 分页获取用户列表
     *
     * @return
     */
    private IPage<UserVO> pageUserVORaw(int pageNum, int pageSize, UserQueryParam param) {
        // 阶段 1.6：分页参数用两个 int 传进来，Page 只在模块内部构造
        Page<User> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        // 自定义 XML + ${ew.customSqlSegment}：条件必须带 u. 前缀，否则和 LEFT JOIN 的 cms_dept 列重名
        // （deleted / create_time 两张表都有，实测不带前缀会回 "Column 'deleted' in where clause is ambiguous"）
        wrapper.apply("u.deleted = 0");
        if (StringUtils.hasText(param.getUsername())) {
            wrapper.apply("u.username LIKE CONCAT('%', {0}, '%')", param.getUsername());
        }
        if (StringUtils.hasText(param.getNickname())) {
            wrapper.apply("u.nickname LIKE CONCAT('%', {0}, '%')", param.getNickname());
        }
        if (param.getStatus() != null) {
            wrapper.apply("u.status = {0}", param.getStatus());
        }
        if (StringUtils.hasText(param.getRole())) {
            wrapper.apply("u.role = {0}", param.getRole());
        }
        if (param.getStartTime() != null) {
            wrapper.apply("u.create_time >= {0}", param.getStartTime());
        }
        if (param.getEndTime() != null) {
            wrapper.apply("u.create_time <= {0}", param.getEndTime());
        }
        wrapper.last("ORDER BY u.create_time DESC");
        return userMapper.selectUserVOPage(page, wrapper);
    }

    /**
     * 根据用户名查询用户
     *
     * @param username
     * @return
     */
    @Override
    public User getByUsername(String username) {
        return baseMapper.selectByUsername(username);
    }

    /**
     * 更新用户
     *
     * @param user
     */
    @Override
    public void updateUser(User user){
        baseMapper.updateById(user);
        // 管理员可能改了昵称/头像 → 刷新该作者文章上的快照（Step 2）
        publishUserProfileChanged(user.getId() == null ? null : user.getId().longValue());
    }

    /**
     * 添加用户
     *
     * @param user
     */
    @Override
    public void addUser(User user) {
        // 对密码进行加密
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        baseMapper.insert(user);
    }

    /**
     * 删除用户
     *
     * @param id
     */
    @Override
    public void deleteUser(Integer id) {
        baseMapper.deleteById(id);
    }

    /**
     * 个人中心/更新当前用户信息
     *
     * @param updateDto
     */
    @Override
    @Transactional
    public void updateCurrentUserProfile(UserProfileUpdateDto updateDto) {
        // 获取当前登录用户
        UserPrincipal principal = (UserPrincipal) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Long currentUserId = principal.getId();

        User user = getById(currentUserId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }

        // 只更新允许修改的字段
        if (StringUtils.hasText(updateDto.getNickname())) {
            user.setNickname(updateDto.getNickname());
        }
        if (StringUtils.hasText(updateDto.getEmail())) {
            user.setEmail(updateDto.getEmail());
        }
        if (StringUtils.hasText(updateDto.getPhone())) {
            user.setPhone(updateDto.getPhone());
        }
        if (updateDto.getGender() != null) {
            user.setGender(updateDto.getGender());
        }
        if (updateDto.getBirthday() != null) {
            user.setBirthday(updateDto.getBirthday());
        }
        if (StringUtils.hasText(updateDto.getRemark())) {
            user.setRemark(updateDto.getRemark());
        }
        if (StringUtils.hasText(updateDto.getAvatar())) {
            user.setAvatar(updateDto.getAvatar());
        }
        if (updateDto.getEmailNotify() != null) {
            user.setEmailNotify(updateDto.getEmailNotify());
        }

        updateById(user);
        // 资料变更（尤其是昵称/头像）后刷新文章快照（Step 2）
        publishUserProfileChanged(currentUserId);
    }


    /**
     * 按用户 ID 更新资料（内部接口调用；不依赖 SecurityContext）。
     *
     * <p>逻辑与 {@link #updateCurrentUserProfile} 一致，仅用户 ID 来源不同：
     * 主站 BFF 已从网关身份拿到 userId，通过 HMAC 内部接口传入。</p>
     *
     * @param userId    用户 ID
     * @param updateDto 可更新字段
     */
    @Override
    public void updateProfileByUserId(Long userId, UserProfileUpdateDto updateDto) {
        if (userId == null) {
            throw new BusinessException("用户 ID 不能为空");
        }
        User user = getById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if (StringUtils.hasText(updateDto.getNickname())) {
            user.setNickname(updateDto.getNickname());
        }
        if (StringUtils.hasText(updateDto.getEmail())) {
            user.setEmail(updateDto.getEmail());
        }
        if (StringUtils.hasText(updateDto.getPhone())) {
            user.setPhone(updateDto.getPhone());
        }
        if (updateDto.getGender() != null) {
            user.setGender(updateDto.getGender());
        }
        if (updateDto.getBirthday() != null) {
            user.setBirthday(updateDto.getBirthday());
        }
        if (StringUtils.hasText(updateDto.getRemark())) {
            user.setRemark(updateDto.getRemark());
        }
        if (StringUtils.hasText(updateDto.getAvatar())) {
            user.setAvatar(updateDto.getAvatar());
        }
        if (updateDto.getEmailNotify() != null) {
            user.setEmailNotify(updateDto.getEmailNotify());
        }
        updateById(user);
        publishUserProfileChanged(userId);
    }

    /**
     * 按用户 ID 修改密码（内部接口用；不依赖 SecurityContext）
     *
     * @param userId      用户 ID
     * @param oldPassword 原密码
     * @param newPassword 新密码
     */
    @Override
    public void updatePasswordByUserId(Long userId, String oldPassword, String newPassword) {
        User user = getById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BusinessException("旧密码错误");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        updateById(user);
    }

    /**
     * 发布"用户资料变更"事件（文章模块消费者据此刷新作者快照）
     *
     * <p>⚠️ 当前用户/文章同进程且没有 outbox：事件在事务提交前发出。
     * 消费端只用到事件字段（覆盖写快照），不依赖数据库是否已提交，现阶段安全；
     * user-service 独立时再纳入 outbox（切割方案 §12）。</p>
     *
     * @param userId 用户ID（可为 null）
     */
    private void publishUserProfileChanged(Long userId) {
        if (userId == null) {
            return;
        }
        User fresh = getById(userId);
        if (fresh == null) {
            return;
        }
        UserProfileChangedEvent event = new UserProfileChangedEvent(
                userId, fresh.getUsername(), fresh.getNickname(), fresh.getAvatar());
        rabbitTemplate.convertAndSend(RabbitMQConfig.USER_PROFILE_EXCHANGE,
                RabbitMQConfig.USER_PROFILE_ROUTING_KEY, event);
    }
    /**
     * 个人中心/更新当前用户密码
     *
     * @param oldPassword
     * @param newPassword
     */
    @Override
    public void updateCurrentUserPassword(String oldPassword, String newPassword) {
        UserPrincipal principal = (UserPrincipal) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = getById(principal.getId());
        // 验证旧密码（需要 passwordEncoder）
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BusinessException("旧密码错误");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        updateById(user);
    }

    /**
     * 通过邮箱修改密码
     *
     * @param email
     * @param newPassword
     * @return
     */
    @Override
    public boolean updatePasswordByEmail(String email, String newPassword) {
        User user = getOne(new LambdaQueryWrapper<User>().eq(User::getEmail, email));
        if (user == null) {
            return false;
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        return updateById(user);
    }

    /**
     *  判断邮箱是否已经注册
     * @return boolean
     */
    @Override
    public boolean getByEmail(String email) {
        return lambdaQuery().eq(User::getEmail, email).exists();
    }

    /**
     * 用户端公开注册（需邮箱验证码，校验在 Controller 层完成）
     * <p>
     * 注册后角色自动设为 user（roleId=3），仅可登录用户端。
     * 相比旧版增加了 phone、gender、birthday、remark、avatar 等字段，
     * 让用户一次性填写更完整的个人资料
     * </p>
     *
     * @param dto 注册信息（username、password、email 必填，其余选填）
     */
    @Override
    @Transactional
    public void registerPublicUser(PublicRegisterDTO dto) {
        // 1. 检查用户名是否已存在
        if (lambdaQuery().eq(User::getUsername, dto.getUsername()).exists()) {
            throw new BusinessException("用户名已存在");
        }
        // 2. 检查邮箱是否已被注册（防止并发绕过 Controller 中的检查）
        if (lambdaQuery().eq(User::getEmail, dto.getEmail()).exists()) {
            throw new BusinessException("邮箱已被注册");
        }
        // 3. 构建用户实体，角色固定为 user（roleId=3）
        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setEmail(dto.getEmail());
        // 昵称：选填，不填则默认用用户名
        user.setNickname(StringUtils.hasText(dto.getNickname()) ? dto.getNickname() : dto.getUsername());
        user.setRole("user");
        user.setRoleId(3L);
        user.setStatus(1);
        // 手机号（选填）
        if (StringUtils.hasText(dto.getPhone())) {
            user.setPhone(dto.getPhone());
        }
        // 性别（选填，默认 0=未知）
        user.setGender(dto.getGender() != null ? dto.getGender() : 0);
        // 生日（选填）
        user.setBirthday(dto.getBirthday());
        // 个性签名/备注（选填）
        if (StringUtils.hasText(dto.getRemark())) {
            user.setRemark(dto.getRemark());
        }
        // 头像：用户上传则用上传的，否则使用默认头像
        user.setAvatar(StringUtils.hasText(dto.getAvatar())
                ? dto.getAvatar()
                : "https://bekish.oss-cn-hangzhou.aliyuncs.com/avatar/2026/03/29/c5b73d0a-5d00-41e8-af86-f2241a35b4cf.webp");
        // 4. 保存用户
        save(user);
    }

    /**
     * 注册（管理端，需验证码）
     *
     * @param dto
     */
    @Override
    @Transactional
    public void register(RegisterDTO dto) {
        // 1. 检查用户名是否已存在
        if (lambdaQuery().eq(User::getUsername, dto.getUsername()).exists()) {
            throw new BusinessException("用户名已存在");
        }
        // 2. 检查邮箱是否已被注册
        if (lambdaQuery().eq(User::getEmail, dto.getEmail()).exists()) {
            throw new BusinessException("邮箱已被注册");
        }

        // todo 这里其实有点硬编码了 但是项目小 所以先这样处理
        // 3. 创建 User 实体并赋值
        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(StringUtils.hasText(dto.getNickname()) ? dto.getNickname() : dto.getUsername());
        user.setEmail(dto.getEmail());
        user.setRole(dto.getRole());
        user.setRoleId(2L);
        user.setDeptId(dto.getDeptId());
        user.setPhone(dto.getPhone());
        user.setGender(dto.getGender() != null ? dto.getGender() : 0);
        user.setBirthday(dto.getBirthday());
        user.setAvatar(StringUtils.hasText(dto.getAvatar()) ? dto.getAvatar() : null);
        user.setStatus(1);


        // 4. 保存用户
        save(user);
    }

    /**
     * {@inheritDoc}
     *
     * <p>直接委托给 Mapper 的自定义 SQL（{@code selectUserIdsPage}），
     * 不经过 MyBatis-Plus 的分页插件 —— 公告推送是按 offset 顺序扫全表，
     * 不需要 count 总数，用 LIMIT offset,size 更省一次查询。</p>
     */
    @Override
    public List<Long> listUserIds(int offset, int size) {
        if (size <= 0 || offset < 0) {
            return Collections.emptyList();
        }
        List<Long> ids = userMapper.selectUserIdsPage(offset, size);
        // Mapper 在极端情况下可能返回 null，统一收敛成空列表，调用方不用判空
        return ids != null ? ids : Collections.emptyList();
    }

    // ==================================================================
    // 供其他模块调用的接口实现（阶段 1.3b）
    // ==================================================================

    /**
     * {@inheritDoc}
     *
     * <p>
     * <b>关键：不用 {@code selectBatchIds}</b>。它生成的是
     * {@code SELECT <所有列>}，会把 {@code password}（BCrypt 密文）、
     * {@code email}、{@code phone}、{@code last_login_ip} 一起从数据库取出来 ——
     * 哪怕我们随后只挑 4 个字段放进 DTO，敏感数据也已经在内存里了。
     * 实测依据（MySQL general_log）：
     * {@code SELECT id,username,password,nickname,email,...,phone,last_login_time FROM cms_user}
     * </p>
     * <p>
     * 所以这里显式指定只查 id / username / nickname / avatar 四列。
     * </p>
     */
    @Override
    public Map<Long, UserBriefDTO> getUserBriefs(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            // 返回空 Map 而不是 null：调用方可以直接 getOrDefault，不用判空
            return Collections.emptyMap();
        }
        return selectBriefRows(userIds, null).stream()
                .collect(Collectors.toMap(User::getId, this::toBrief));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserBriefDTO getUserBrief(Long userId) {
        if (userId == null) {
            return null;
        }
        List<User> rows = selectBriefRows(null, userId);
        return rows.isEmpty() ? null : toBrief(rows.get(0));
    }

    /**
     * {@inheritDoc}
     *
     * <p>这里需要 email 和 email_notify，所以查 5 列 —— 但仍然<b>不包含 password</b>。</p>
     */
    @Override
    public UserEmailProfileDTO getEmailProfile(Long userId) {
        if (userId == null) {
            return null;
        }
        List<User> rows = userMapper.selectList(new LambdaQueryWrapper<User>()
                .select(User::getId, User::getEmail, User::getEmailNotify,
                        User::getNickname, User::getUsername)
                .eq(User::getId, userId));
        if (rows.isEmpty()) {
            return null;
        }
        User user = rows.get(0);
        UserEmailProfileDTO dto = new UserEmailProfileDTO();
        dto.setId(user.getId());
        dto.setEmail(user.getEmail());
        dto.setEmailNotify(user.getEmailNotify());
        dto.setNickname(user.getNickname());
        dto.setUsername(user.getUsername());
        return dto;
    }

    /**
     * 查用户，且只取"展示需要的 4 列"（不含 password / email / phone / IP）
     *
     * @param ids  按ID批量查（与 userId 二选一）
     * @param userId 按单个ID查（与 ids 二选一）
     * @return 只填了 id/username/nickname/avatar 的实体列表
     */
    private List<User> selectBriefRows(Collection<Long> ids, Long userId) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>()
                .select(User::getId, User::getUsername, User::getNickname, User::getAvatar);
        if (ids != null) {
            wrapper.in(User::getId, ids);
        }
        if (userId != null) {
            wrapper.eq(User::getId, userId);
        }
        return userMapper.selectList(wrapper);
    }

    /**
     * User 实体 → 精简信息 DTO
     * <p>只挑展示需要的 4 个字段，其余（密码、邮箱、手机、IP…）一律不出去。</p>
     *
     * @param user 用户实体
     * @return 精简信息
     */
    private UserBriefDTO toBrief(User user) {
        UserBriefDTO dto = new UserBriefDTO();
        dto.setId(user.getId());
        dto.setUsername(user.getUsername());
        dto.setNickname(user.getNickname());
        dto.setAvatar(user.getAvatar());
        return dto;
    }
    /**
     * {@inheritDoc}
     *
     * <p>显式 select，<b>不含 password</b>；字段集合与改造前的整实体读取保持一致。</p>
     */
    @Override
    public UserProfileDTO getPublicProfile(Long userId) {
        if (userId == null) {
            return null;
        }
        List<User> rows = userMapper.selectList(new LambdaQueryWrapper<User>()
                .select(User::getId, User::getUsername, User::getNickname, User::getAvatar,
                        User::getRemark, User::getEmail, User::getEmailNotify,
                        User::getPhone, User::getGender, User::getBirthday, User::getCreateTime)
                .eq(User::getId, userId));
        if (rows.isEmpty()) {
            return null;
        }
        User u = rows.get(0);
        UserProfileDTO dto = new UserProfileDTO();
        dto.setId(u.getId());
        dto.setUsername(u.getUsername());
        dto.setNickname(u.getNickname());
        dto.setAvatar(u.getAvatar());
        dto.setRemark(u.getRemark());
        dto.setEmail(u.getEmail());
        dto.setEmailNotify(u.getEmailNotify());
        dto.setPhone(u.getPhone());
        dto.setGender(u.getGender());
        dto.setBirthday(u.getBirthday());
        dto.setCreateTime(u.getCreateTime());
        return dto;
    }
    /**
     * {@inheritDoc}
     *
     * <p>只更新两列，不做 read-modify-write（并发登录时不会互相覆盖其他字段）。</p>
     */
    @Override
    public void recordLogin(String username, String clientIp) {
        if (username == null) {
            return;
        }
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getUsername, username)
                .set(User::getLastLoginTime, java.time.LocalDateTime.now())
                .set(User::getLastLoginIp, clientIp));
    }

    /**
     * {@inheritDoc}
     *
     * <p>Wrapper added in phase 1.5: the public method returns PageResult,
     * while the query still uses MyBatis-Plus IPage internally.</p>
     */
    @Override
    public PageResult<UserVO> pageUserVO(int pageNum, int pageSize, UserQueryParam param) {
        IPage<UserVO> __p = pageUserVORaw(pageNum, pageSize, param);
        fillFollowCounts(__p.getRecords());
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }

    /**
     * 批量填充关注数/粉丝数（阶段 4.6：数据来自交互域内部接口，不跨域读表）
     *
     * @param records 当前页用户 VO
     */
    private void fillFollowCounts(List<UserVO> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        try {
            List<Long> ids = records.stream()
                    .map(UserVO::getId)
                    .filter(java.util.Objects::nonNull)
                    .collect(Collectors.toList());
            if (ids.isEmpty()) {
                return;
            }
            String idText = ids.stream().map(String::valueOf).collect(Collectors.joining(","));
            org.example.cmsadmin.common.result.Result<List<FollowCountDTO>> result =
                    followCountClient.getFollowCounts(idText);
            if (result == null || result.getCode() == null || result.getCode() != 200
                    || result.getData() == null) {
                return;
            }
            Map<Long, FollowCountDTO> countMap = result.getData().stream()
                    .filter(c -> c.getUserId() != null)
                    .collect(Collectors.toMap(FollowCountDTO::getUserId, c -> c, (a, b) -> a));
            for (UserVO vo : records) {
                FollowCountDTO c = countMap.get(vo.getId());
                if (c != null) {
                    vo.setFollowingCount(c.getFollowingCount() == null ? 0 : c.getFollowingCount().intValue());
                    vo.setFollowerCount(c.getFollowerCount() == null ? 0 : c.getFollowerCount().intValue());
                }
            }
        } catch (Exception e) {
            // 关注数只是列表展示字段，取不到不影响用户管理主流程
            log.warn("批量查关注数失败: {}", e.getMessage());
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long countAll() {
        Long c = baseMapper.selectCount(null);
        return c == null ? 0L : c;
    }
}


