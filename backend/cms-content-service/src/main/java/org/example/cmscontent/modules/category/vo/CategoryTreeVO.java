package org.example.cmscontent.modules.category.vo;

import lombok.Data;

import java.util.List;

@Data
public class CategoryTreeVO {
    private Long id;
    private Long parentId;
    private String name;
    private String alias;
    private String description;
    private Integer sort;
    private Integer status;
    private List<CategoryTreeVO> children;
}
