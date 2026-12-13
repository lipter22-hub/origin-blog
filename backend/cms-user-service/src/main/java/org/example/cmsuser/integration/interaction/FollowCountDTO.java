package org.example.cmsuser.integration.interaction;

import lombok.Data;

import java.io.Serializable;

/**
 * 关注数（阶段 4.6，来自 interaction-service 内部接口）。
 */
@Data
public class FollowCountDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户 ID */
    private Long userId;

    /** 关注数 */
    private Long followingCount;

    /** 粉丝数 */
    private Long followerCount;
}