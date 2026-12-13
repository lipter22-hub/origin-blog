package org.example.cmsinteraction.modules.follow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户关注实体，记录关注者与被关注者之间的多对多关系
 * <p>
 * follower_id = 关注者（粉丝），followed_id = 被关注者（作者）
 * </p>
 */
@Data
@TableName("cms_user_follow")
public class UserFollow {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关注者ID（粉丝） */
    private Long followerId;

    /** 被关注者ID（作者） */
    private Long followedId;

    /** 关注时间 */
    private LocalDateTime createTime;
}
