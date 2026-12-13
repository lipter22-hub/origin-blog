package org.example.cmsuser.modules.menu.service;

import org.example.cmsuser.modules.menu.entity.Menu;
import org.example.cmsuser.modules.menu.vo.MenuTreeVO;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

public interface MenuService {
    /**
     * 根据角色ID获取菜单树
     *
     * @param roleId
     * @return
     */
    List<MenuTreeVO> getMenuTreeByRoleId(Long roleId);

    /**
     * 根据角色ID获取权限列表
     *
     * @param roleId
     * @return
     */
    List<String> getPermissionsByRoleId(Long roleId);

    /**
     * 获取完整菜单树
     *
     * @return
     */
    List<MenuTreeVO> getMenuTree(String name, Integer type, Integer status);               // 获取完整菜单树（用于菜单管理页面）
    /**
     * 获取菜单详情
     *
     * @param id
     * @return
     */
    Menu getMenuDetail(Long id);                  // 获取菜单详情
    /**
     * 新增菜单
     *
     * @param menu
     * @return
     */
    boolean addMenu(Menu menu);                   // 新增菜单

    /**
     *  更新菜单
     * @param menu
     * @return
     */
    boolean updateMenu(Menu menu);                // 更新菜单
    /**
     * 删除菜单
     *
     * @param id
     * @return
     */

    boolean deleteMenu(Long id);                  // 删除菜单（需校验）
}
