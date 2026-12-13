package org.example.cmscontent.modules.tag.dto;

import lombok.Data;

/**
 * 标签精简信息（供其他模块做展示，例如文章列表回填标签名）
 *
 * <p>
 * 只需要 id 和 name 两个字段。Tag 实体里的 {@code articleCount}、
 * {@code createTime} 等属于标签模块内部的维护字段，其他模块不需要知道。
 * </p>
 */
@Data
public class TagBriefDTO {

    /** 标签ID */
    private Long id;

    /** 标签名称 */
    private String name;
}
