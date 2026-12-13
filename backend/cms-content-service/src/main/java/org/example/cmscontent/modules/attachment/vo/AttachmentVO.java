package org.example.cmscontent.modules.attachment.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AttachmentVO {
    private Long id;
    private String name;
    private String url;
    private Long size;
    private String type;
    private String extension;
    private String username;    // 注意统一小写
    private LocalDateTime createTime;
}
