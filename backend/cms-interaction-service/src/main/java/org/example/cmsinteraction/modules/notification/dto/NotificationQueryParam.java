package org.example.cmsinteraction.modules.notification.dto;

import lombok.Data;

@Data
public class NotificationQueryParam {
    private Integer isRead;
    private Integer pageSize = 1;
    private Integer pageNum = 10;
}
