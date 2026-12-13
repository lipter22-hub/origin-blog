package org.example.cmsinteraction.modules.follow.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 批量关注数（阶段 4.6，用户域用户列表经内部接口取数）。
 *
 * <p>用户分页要显示"关注数/粉丝数"，但 `cms_user_follow` 归交互域；
 * user-service 不再直读该表，改为调本域批量接口。</p>
 */
@Data
public class FollowCountDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户 ID */
    private Long userId;

    /** 该用户关注了多少人 */
    private Long followingCount;

    /** 多少人关注了该用户 */
    private Long followerCount;
}
