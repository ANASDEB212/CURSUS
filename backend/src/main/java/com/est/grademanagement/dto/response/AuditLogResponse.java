package com.est.grademanagement.dto.response;

import com.est.grademanagement.enums.AuditAction;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class AuditLogResponse {
    private Long id;
    private String entityType;
    private Long entityId;
    private AuditAction action;
    private String oldValue;
    private String newValue;
    private String performedByUsername;
    private LocalDateTime performedAt;
    private String ipAddress;
}
