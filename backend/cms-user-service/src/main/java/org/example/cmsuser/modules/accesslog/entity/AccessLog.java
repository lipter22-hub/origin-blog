package org.example.cmsuser.modules.accesslog.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
@TableName("cms_access_log")
public class AccessLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String ip;
    private String pageUrl;
    private Long articleId;
    private String userAgent;
    private String referer;
    private Long userId;
    @TableField(fill = FieldFill.INSERT)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime accessTime;
}
