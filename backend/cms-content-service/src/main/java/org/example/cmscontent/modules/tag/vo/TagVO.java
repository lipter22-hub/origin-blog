package org.example.cmscontent.modules.tag.vo;

import lombok.Data;

/**
 * 标签展示视图（对外接口返回）
 *
 * <h3>为什么不再直接返回 {@code Tag} 实体</h3>
 * <p>
 * 改造前 {@code PublicTagController} 的 {@code /public/tags/all} 和
 * {@code /public/tags/hot} 都返回 {@code List<Tag>} —— 也就是把 {@code cms_tag}
 * 表的行原样序列化给前端。这样做的后果不是"现在有问题"，而是：
 * </p>
 * <ul>
 *   <li>标签表将来**加任何字段**（比如内部权重、运营标记），都会自动出现在公开响应里</li>
 *   <li>响应字段由**表结构**决定，而不是由 API 需求决定</li>
 * </ul>
 *
 * <h3>字段是按前端实际用途定的（已核对）</h3>
 * <ul>
 *   <li>{@code id} / {@code name} —— Write 页面标签选择器（cms-web/src/views/Write/index.vue）</li>
 *   <li>{@code articleCount} —— 首页标签云显示数量（cms-web/src/components/Layout.vue:351
 *       的 <code>{{ tag.articleCount }}</code>）</li>
 * </ul>
 * <p>
 * {@code createTime} 前端没有用到，所以不放进 VO。
 * </p>
 */
@Data
public class TagVO {

    /** 标签ID */
    private Long id;

    /** 标签名 */
    private String name;

    /** 该标签下的文章数（首页标签云显示用） */
    private Integer articleCount;
}
