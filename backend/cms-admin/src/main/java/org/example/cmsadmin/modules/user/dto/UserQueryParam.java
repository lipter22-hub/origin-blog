package org.example.cmsadmin.modules.user.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class UserQueryParam {
    private String username;
    private String nickname;
    private Integer status;
    private String role;
    private LocalDateTime startTime;  // 可选：创建时间起始
    private LocalDateTime endTime;    // 可选：创建时间结束
}
