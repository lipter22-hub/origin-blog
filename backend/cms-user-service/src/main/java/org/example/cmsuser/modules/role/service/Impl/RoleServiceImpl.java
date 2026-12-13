package org.example.cmsuser.modules.role.service.Impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.example.cmsuser.modules.role.entity.Role;
import org.example.cmsuser.modules.role.mapper.RoleMapper;
import org.example.cmsuser.modules.role.service.RoleService;
import org.example.cmsuser.modules.role.entity.RoleMenu;
import org.example.cmsuser.modules.role.mapper.RoleMenuMapper;
import org.springframework.stereotype.Service;

/**
 * 角色服务实现。
 *
 * <p>
 * <b>阶段 1.3b 之前这个类没有 {@code @Service} 注解</b>，也就是说它从来没被注册成 bean，
 * 菜单模块只能绕过它去直接查 {@code RoleMapper} / {@code RoleMenuMapper}。
 * 现在补上注解并接管这两张表的查询职责。
 * </p>
 */
@Service
@RequiredArgsConstructor
public class RoleServiceImpl extends ServiceImpl<RoleMapper, Role> implements RoleService {

    private final RoleMapper roleMapper;
    private final RoleMenuMapper roleMenuMapper;

    /**
     * {@inheritDoc}
     */
    @Override
    public String getRoleCode(Long roleId) {
        if (roleId == null) {
            return null;
        }
        Role role = roleMapper.selectById(roleId);
        return role != null ? role.getCode() : null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>这里就是原来 {@code MenuServiceImpl} 里那行
     * {@code roleMenuMapper.selectCount(new LambdaQueryWrapper<RoleMenu>().eq(RoleMenu::getMenuId, id))}。
     * 逻辑一字未改，只是搬到了"拥有这张表"的模块里。</p>
     */
    @Override
    public long countRolesUsingMenu(Long menuId) {
        if (menuId == null) {
            return 0L;
        }
        Long count = roleMenuMapper.selectCount(
                new LambdaQueryWrapper<RoleMenu>().eq(RoleMenu::getMenuId, menuId));
        return count != null ? count : 0L;
    }
}
