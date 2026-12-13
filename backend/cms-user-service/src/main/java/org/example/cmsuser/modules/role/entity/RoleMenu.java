package org.example.cmsuser.modules.role.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@TableName("cms_role_menu")
@Schema(description = "角色菜单关联实体")
public class RoleMenu {
    private Long roleId;
    private Long menuId;
}
