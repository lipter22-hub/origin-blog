package org.example.cmsuser.modules.menu.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.example.cmsuser.modules.menu.entity.Menu;

import java.util.List;

@Mapper
public interface MenuMapper extends BaseMapper<Menu> {
    /**
     * 根据角色ID查询权限标识列表
     *
     * @param roleId 角色ID
     * @return 权限标识列表
     */
    List<String> selectPermissionsByRoleId(Long roleId);

    /**
     * 根据角色ID查询菜单树
     *
     * @param roleId 角色ID
     * @return 菜单树
     */
    List<Menu> selectMenuTreeByRoleId(Long roleId);

    /**
     * 查询所有菜单，用于构建菜单树 按 sort 升序
     *
     * @return 菜单树
     */
    @Select("SELECT * FROM cms_menu WHERE deleted = 0 ORDER BY sort ASC")
    List<Menu> selectAllOrderBySort();
}
