package org.example.cmscontent.modules.attachment.dto;

import lombok.Data;

@Data
public class AttachmentQueryParam {
    private String name;
    private String type;
    private Integer pageNum = 1;
    private Integer pageSize = 10;

}
