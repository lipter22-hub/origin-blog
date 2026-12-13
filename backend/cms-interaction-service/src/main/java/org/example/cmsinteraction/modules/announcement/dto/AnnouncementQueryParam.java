package org.example.cmsinteraction.modules.announcement.dto;

import lombok.Data;

@Data
public class AnnouncementQueryParam {
    private String title;
    private Integer status;
    private Integer pageNum = 1;
    private Integer pageSize = 10;
}
