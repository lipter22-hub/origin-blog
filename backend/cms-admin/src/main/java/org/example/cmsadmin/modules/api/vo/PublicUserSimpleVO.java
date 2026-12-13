package org.example.cmsadmin.modules.api.vo;

import lombok.Data;

/**
 * 作者简略信息视图对象
 * <p>
 * 用于文章详情页右侧作者名片展示，只暴露必要的公开信息
 * </p>
 */
@Data
public class PublicUserSimpleVO {
    /** 用户ID */
    private Long id;
    /** 用户名 */
    private String username;
    /** 用户昵称 */
    private String nickname;
    /** 头像URL */
    private String avatar;
    /** 发表文章数 */
    private Integer articleCount;
}