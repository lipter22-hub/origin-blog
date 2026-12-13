package org.example.cmscontent.modules.article.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

@Data
public class My_ArticleQueryParam {
    private Integer pageNum = 1;
    private Integer pageSize = 10;
    private String title;
    private Integer status;
    private Long authorId;
    private String authorName;   // 作者名称（模糊查询）
//    private Integer userTop;  // 0未置顶 1置顶   用户自己的文章置顶情况
    // 分类ID
    private Integer categoryId;
    //时间段
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private String startTime;
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private String endTime;
}
