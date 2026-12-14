package com.est.grademanagement.service;

import com.est.grademanagement.dto.response.AuditLogResponse;
import com.est.grademanagement.entity.AuditLog;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.AuditAction;
import com.est.grademanagement.repository.AuditLogRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(String entityType, Long entityId, AuditAction action,
                    Object oldValue, Object newValue, User performedBy, String ipAddress) {
        try {
            AuditLog auditLog = AuditLog.builder()
                    .entityType(entityType)
                    .entityId(entityId)
                    .action(action)
                    .oldValue(oldValue != null ? objectMapper.writeValueAsString(oldValue) : null)
                    .newValue(newValue != null ? objectMapper.writeValueAsString(newValue) : null)
                    .performedBy(performedBy)
                    .ipAddress(ipAddress)
                    .build();
            auditLogRepository.save(auditLog);
        } catch (Exception e) {
            log.error("Failed to save audit log for entity {} id {}", entityType, entityId, e);
        }
    }

    public List<AuditLogResponse> getByEntity(String entityType, Long entityId) {
        return auditLogRepository.findByEntityTypeAndEntityId(entityType, entityId)
                .stream().map(this::toResponse).toList();
    }

    public List<AuditLogResponse> getByUser(Long userId) {
        return auditLogRepository.findByPerformedById(userId)
                .stream().map(this::toResponse).toList();
    }

    private AuditLogResponse toResponse(AuditLog log) {
        return AuditLogResponse.builder()
                .id(log.getId())
                .entityType(log.getEntityType())
                .entityId(log.getEntityId())
                .action(log.getAction())
                .oldValue(log.getOldValue())
                .newValue(log.getNewValue())
                .performedByUsername(log.getPerformedBy() != null
                        ? log.getPerformedBy().getUsername() : null)
                .performedAt(log.getPerformedAt())
                .ipAddress(log.getIpAddress())
                .build();
    }
}
