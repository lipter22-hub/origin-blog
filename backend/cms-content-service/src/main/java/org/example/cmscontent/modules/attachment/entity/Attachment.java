package org.example.cmscontent.modules.attachment.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
@TableName("cms_attachment")
@Schema(description = "附件实体")
public class Attachment {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;
    private String url;
    private Long size;
    private String type;        // image/video/file
    private String extension;
    private Long userId;
    private String username;

    @TableField(fill = FieldFill.INSERT)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    @TableLogic
    private Integer deleted;
}

