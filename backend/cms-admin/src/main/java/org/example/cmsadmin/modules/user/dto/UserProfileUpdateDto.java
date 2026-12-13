package org.example.cmsadmin.modules.user.dto;

import lombok.Data;

import java.time.LocalDate;

@Data
public class UserProfileUpdateDto {
    private String nickname;
    private String email;
    private String phone;
    private Integer gender;
    private LocalDate birthday;
    private String remark;
    private String avatar;
    /** 邮件通知开关：1=开启 0=关闭 */
    private Integer emailNotify;
}
