package org.example.cmsinteraction.modules.notification.dto;

import lombok.Data;

import java.util.List;

@Data
public class MarkReadRequest {
    private List<Long> ids;
    // getter, setter
}
