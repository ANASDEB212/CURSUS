package com.est.grademanagement.controller;

import com.est.grademanagement.dto.response.AuditLogResponse;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.GradeRepository;
import com.est.grademanagement.repository.UserRepository;
import com.est.grademanagement.service.AuditLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
@Tag(name = "Audit", description = "Audit log queries")
public class AuditLogController {

    private final AuditLogService auditLogService;
    private final GradeRepository gradeRepository;
    private final UserRepository userRepository;

    @GetMapping("/grade/{gradeId}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Get audit logs for a specific grade")
    public ResponseEntity<List<AuditLogResponse>> getByGrade(@PathVariable Long gradeId) {
        if (!gradeRepository.existsById(gradeId))
            throw new ResourceNotFoundException("Grade", gradeId);
        return ResponseEntity.ok(auditLogService.getByEntity("Grade", gradeId));
    }

    @GetMapping("/user/{userId}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Get audit logs performed by a user")
    public ResponseEntity<List<AuditLogResponse>> getByUser(@PathVariable Long userId) {
        if (!userRepository.existsById(userId))
            throw new ResourceNotFoundException("User", userId);
        return ResponseEntity.ok(auditLogService.getByUser(userId));
    }

    @GetMapping("/entity/{type}/{entityId}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Get audit logs for any entity by type and ID")
    public ResponseEntity<List<AuditLogResponse>> getByEntity(
            @PathVariable String type,
            @PathVariable Long entityId) {
        return ResponseEntity.ok(auditLogService.getByEntity(type, entityId));
    }
}
