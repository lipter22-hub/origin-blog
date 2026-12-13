package org.example.cmsuser.modules.role.service;

import org.example.cmsuser.modules.role.entity.Role;

/**
 * 角色服务。
 *
 * <p>
 * 阶段 1.3b：菜单模块以前直接 import {@code RoleMapper} / {@code RoleMenuMapper}
 * 查 {@code cms_role} 和 {@code cms_role_menu}。现在这两个表归角色域所有，
 * 对外只暴露下面两个语义明确的方法，菜单模块不再需要知道表长什么样。
 * </p>
 */
public interface RoleService {

    /**
     * 查询角色编码（如 admin / editor）
     *
     * <p>菜单模块用它来决定"该角色能看到哪些菜单"。返回 {@code null}
     * 表示角色不存在 —— 缺省值（例如回退成 editor）由调用方决定，
     * 因为那是调用方的业务策略，不该固化在角色模块里。</p>
     *
     * @param roleId 角色ID
     * @return 角色编码；角色不存在或入参为 null 时返回 null
     */
    String getRoleCode(Long roleId);

    /**
     * 统计有多少个角色正在使用某个菜单（菜单删除前的占用校验）
     *
     * <p>取代菜单模块直接 {@code roleMenuMapper.selectCount(...)}。
     * {@code cms_role_menu} 是角色与菜单的关联表，归角色域维护，
     * 所以这个统计由角色服务提供。</p>
     *
     * @param menuId 菜单ID
     * @return 关联的角色数量；入参为 null 时返回 0
     */
    long countRolesUsingMenu(Long menuId);
}
