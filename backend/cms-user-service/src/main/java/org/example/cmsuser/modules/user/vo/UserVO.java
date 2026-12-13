package org.example.cmsuser.modules.user.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.example.cmsuser.modules.user.entity.User;

import java.util.List;
import java.util.Map;

@Data
@EqualsAndHashCode(callSuper = true)
public class UserVO extends User {
    @Schema(description = "部门名称")
    private String deptName;
    @Schema(description = "部门ID")
    private Long deptId;

    @Schema(description = "关注数")
    private Integer followingCount;

    @Schema(description = "粉丝数")
    private Integer followerCount;
}
