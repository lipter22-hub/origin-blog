package org.example.cmscontent.modules.page.dto;

import lombok.Data;

@Data
public class PageQueryParam {
    private Integer pageNum = 1;
    private Integer pageSize = 10;
    //页面标题
    private String title;
    // 状态
    private Integer status;
}
