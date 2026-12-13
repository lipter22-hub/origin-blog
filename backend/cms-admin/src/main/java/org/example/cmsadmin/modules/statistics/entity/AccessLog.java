package org.example.cmsadmin.modules.statistics.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class AccessLog {
    private Long id;
    private String pageUrl;
    private String ip;
    private Long userId;
    private LocalDateTime accessTime;
    private String referer;
    private String userAgent;
}
