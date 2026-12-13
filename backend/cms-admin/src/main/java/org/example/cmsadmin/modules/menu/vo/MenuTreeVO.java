package org.example.cmsadmin.modules.menu.vo;

import lombok.Data;

import java.util.List;

@Data
public class MenuTreeVO {
    private Long id;
    private Long parentId;
    private String name;
    private String path;
    private String component;
    private String icon;
    private String permission;
    private Integer type;
    private Integer sort;
    private Integer status;
    private List<MenuTreeVO> children;
}
