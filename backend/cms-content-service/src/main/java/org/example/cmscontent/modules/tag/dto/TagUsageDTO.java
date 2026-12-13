package org.example.cmscontent.modules.tag.dto;

import lombok.Data;

/**
 * 标签使用次数（供统计场景，例如"我的文章里各标签被用了多少次"）
 *
 * <p>
 * 只有 name 和 count 两个字段。刻意<b>不带 tagId</b>：
 * 统计场景只需要"标签名 + 次数"给人看，ID 属于内部标识。
 * 如果将来需要在前端跳转到标签页，再加 id 字段（那时它才有用途）。
 * </p>
 */
@Data
public class TagUsageDTO {

    /** 标签名称 */
    private String name;

    /** 使用次数 */
    private long count;

    /**
     * 构造
     *
     * @param name  标签名
     * @param count 次数
     */
    public TagUsageDTO(String name, long count) {
        this.name = name;
        this.count = count;
    }
}
