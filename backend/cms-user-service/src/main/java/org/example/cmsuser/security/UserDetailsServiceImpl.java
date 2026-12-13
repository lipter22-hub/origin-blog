package org.example.cmsuser.security;


import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;

import org.example.cmsuser.modules.menu.mapper.MenuMapper;
import org.example.cmsuser.modules.role.entity.Role;
import org.example.cmsuser.modules.role.mapper.RoleMapper;
import org.example.cmsuser.modules.user.entity.User;
import org.example.cmsuser.modules.user.mapper.UserMapper;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import org.example.cmscommon.web.security.UserPrincipal;

@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {
// 只是负责取数据 这个类
    private final UserMapper userMapper;
    private final MenuMapper menuMapper;// 用于查询权限
    private final RoleMapper roleMapper;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (user == null) {
            throw new UsernameNotFoundException("用户不存在"+ username);
        }
        // 获取角色标识（code）
        Role role = roleMapper.selectById(user.getRoleId());
        String roleCode = role.getCode(); // 如 "admin"

        // 获取权限标识列表（按钮权限）
        List<String> permissions = menuMapper.selectPermissionsByRoleId(user.getRoleId());

        // 构建 Spring Security 的 UserDetails 对象
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + roleCode));
        permissions.forEach(p -> authorities.add(new SimpleGrantedAuthority(p)));

        // 返回自定义 UserPrincipal
        return new UserPrincipal(
                user.getId(),
                user.getUsername(),
                user.getPassword(),
                roleCode,
                user.getAvatar(),
                user.getNickname(),
                user.getRoleId(),
                authorities
        );
    }
}
