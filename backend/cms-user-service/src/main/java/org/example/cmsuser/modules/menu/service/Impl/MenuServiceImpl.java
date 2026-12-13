package org.example.cmsuser.modules.menu.service.Impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsuser.modules.menu.entity.Menu;
import org.example.cmsuser.modules.menu.mapper.MenuMapper;
import org.example.cmsuser.modules.menu.service.MenuService;
import org.example.cmsuser.modules.menu.vo.MenuTreeVO;
import org.example.cmsuser.modules.role.service.RoleService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.*;

/**
 * 菜单服务实现
 *
 * <p>
 * <b>阶段 1.3b</b>：这里【不再】直接注入 {@code RoleMapper} / {@code RoleMenuMapper}。
 * 菜单模块原来看得懂 {@code cms_role} 和 {@code cms_role_menu} 两张表，
 * 现在改成只问角色模块："这个角色的编码是什么？"、"这个菜单被多少角色用了？"。
 * </p>
 */
@Service
@RequiredArgsConstructor
public class MenuServiceImpl extends ServiceImpl<MenuMapper, Menu> implements MenuService {
    private  final MenuMapper menuMapper;

    /**
     * 角色模块的服务接口（替代 RoleMapper + RoleMenuMapper）。
     * 角色与菜单的关联表归角色域维护，菜单模块只需要两个语义化查询。
     */
    private final RoleService roleService;
    /**
     * 根据角色 ID 获取菜单树
     *
     * @param roleId 角色 ID
     * @return 菜单树
     */
    @Override
    public List<MenuTreeVO> getMenuTreeByRoleId(Long roleId) {
        // 1. 获取角色代码（角色不存在时回退成 editor —— 这是菜单模块自己的策略）
        String roleCode = roleService.getRoleCode(roleId);
        if (roleCode == null) {
            roleCode = "editor";
        }

        // 2. 查询菜单
        List<Menu> menus = baseMapper.selectMenuTreeByRoleId(roleId);
        List<MenuTreeVO> tree = buildTree(menus);

        // 3. 根据角色修改菜单名称
        if (!"admin".equals(roleCode)) {
            renameMenu(tree, "/articles", "文章列表");
        }

        return tree;
    }

    /**
     * 根据角色 ID 获取权限列表
     *
     * @param roleId 角色 ID
     * @return 权限列表
     */
    @Override
    public List<String> getPermissionsByRoleId(Long roleId) {
        return baseMapper.selectPermissionsByRoleId(roleId);
    }

    /**
     * 构建菜单树
     */
    private List<MenuTreeVO> buildTree(List<Menu> menus) {
        if (menus == null || menus.isEmpty()) {
            return Collections.emptyList();
        }

        List<MenuTreeVO> tree = new ArrayList<>();
        Map<Long, MenuTreeVO> map = new HashMap<>();

        // 先将所有 Menu 转换为 MenuTreeVO，并存入 map
        for (Menu menu : menus) {
            MenuTreeVO node = new MenuTreeVO();
            BeanUtils.copyProperties(menu, node);
            map.put(node.getId(), node);
        }

        // 构建父子关系
        for (MenuTreeVO node : map.values()) {
            if (node.getParentId() == 0) {
                tree.add(node);
            } else {
                MenuTreeVO parent = map.get(node.getParentId());
                if (parent != null) {
                    if (parent.getChildren() == null) {
                        parent.setChildren(new ArrayList<>());
                    }
                    parent.getChildren().add(node);
                }
            }
        }

        // 按 sort 排序（升序）
        tree.sort(Comparator.comparing(MenuTreeVO::getSort));
        return tree;
    }


    /**
     * 获取菜单树
     */
    @Override
    public List<MenuTreeVO> getMenuTree(String name,Integer type,Integer status) {
        List<Menu> allMenus = menuMapper.selectAllOrderBySort();
        // 先构建完整树
        List<MenuTreeVO> fullTree = buildTree(allMenus, 0L);
        // 如果没有搜索条件，直接返回完整树
        if (StringUtils.isEmpty(name) && type == null && status == null) {
            return fullTree;
        }
        // 根据条件过滤树
        return filterTree(fullTree, name, type, status);
    }

    /**
     * 添加菜单
     */
    @Override
    public boolean addMenu(Menu menu) {
        // 可做权限标识唯一性校验（type=2 时 permission 不能重复）
        if (menu.getType() == 2 && StringUtils.hasText(menu.getPermission())) {
            long count = lambdaQuery().eq(Menu::getPermission, menu.getPermission()).count();
            if (count > 0) {
                throw new BusinessException("权限标识已存在");
            }
        }
        return save(menu);
    }

    /**
     * 修改菜单
     */
    @Override
    public boolean updateMenu(Menu menu) {
        // 同样可做权限标识唯一性校验（排除自身）
        if (menu.getType() == 2 && StringUtils.hasText(menu.getPermission())) {
            long count = lambdaQuery().eq(Menu::getPermission, menu.getPermission())
                    .ne(menu.getId() != null, Menu::getId, menu.getId())
                    .count();
            if (count > 0) {
                throw new BusinessException("权限标识已存在");
            }
        }
        return updateById(menu);
    }

    /**
     * 删除菜单
     */
    @Override
    public boolean deleteMenu(Long id) {
        // 检查是否有子菜单
        long childCount = lambdaQuery().eq(Menu::getParentId, id).count();
        if (childCount > 0) {
            throw new BusinessException("请先删除子菜单");
        }
        // 检查是否被角色关联（问角色模块，不再直接查 cms_role_menu）
        long roleCount = roleService.countRolesUsingMenu(id);
        if (roleCount > 0) {
            throw new BusinessException("该菜单已分配给角色，请先解除关联");
        }
        return removeById(id);
    }

    /**
     * 获取菜单详情
     */
    @Override
    public Menu getMenuDetail(Long id) {
        return getById(id);
    }

    // 递归构建菜单树
    private List<MenuTreeVO> buildTree(List<Menu> menus, Long parentId) {
        List<MenuTreeVO> tree = new ArrayList<>();
        for (Menu menu : menus) {
            if (menu.getParentId().equals(parentId)) {
                MenuTreeVO node = new MenuTreeVO();
                BeanUtils.copyProperties(menu, node);
                node.setChildren(buildTree(menus, menu.getId()));
                tree.add(node);
            }
        }
        // 按 sort 排序（已在 SQL 中排序，但子节点可能未排序，这里再次确保）
        tree.sort(Comparator.comparing(MenuTreeVO::getSort));
        return tree;
    }


    private List<MenuTreeVO> filterTree(List<MenuTreeVO> nodes, String name, Integer type, Integer status) {
        List<MenuTreeVO> result = new ArrayList<>();
        for (MenuTreeVO node : nodes) {
            // 递归过滤子节点
            List<MenuTreeVO> filteredChildren = filterTree(node.getChildren(), name, type, status);

            // 判断当前节点是否满足条件
            boolean match = true;
            if (StringUtils.hasText(name) && !node.getName().contains(name)) {
                match = false;
            }
            if (type != null && !node.getType().equals(type)) {
                match = false;
            }
            if (status != null && !node.getStatus().equals(status)) {
                match = false;
            }

            // 如果当前节点匹配，或者有子节点匹配，则保留该节点
            if (match || !filteredChildren.isEmpty()) {
                MenuTreeVO newNode = new MenuTreeVO();
                BeanUtils.copyProperties(node, newNode);
                newNode.setChildren(filteredChildren);
                result.add(newNode);
            }
        }
        return result;
    }

    /**
     * 递归修改菜单名称
     */
    private void renameMenu(List<MenuTreeVO> menus, String targetPath, String newName) {
        for (MenuTreeVO menu : menus) {
//            System.out.println("检查菜单：" + menu.getPath() + " - " + menu.getName());
            if (targetPath.equals(menu.getPath())) {
//                System.out.println("找到匹配菜单，重命名：" + menu.getName() + " -> " + newName);
                menu.setName(newName);
            }
            if (menu.getChildren() != null) {
                renameMenu(menu.getChildren(), targetPath, newName);
            }
        }
    }
}