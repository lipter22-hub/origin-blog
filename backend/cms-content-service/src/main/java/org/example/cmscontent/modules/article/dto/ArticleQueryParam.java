package org.example.cmscontent.modules.article.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

@Data
public class ArticleQueryParam {
    private Integer pageNum = 1;
    private Integer pageSize = 10;
    private String title;
    private Integer status;
    private String authorName;   // 作者名称（模糊查询）
    // 分类ID
    private Integer categoryId;
    //时间段
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private String startTime;
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private String endTime;
}
