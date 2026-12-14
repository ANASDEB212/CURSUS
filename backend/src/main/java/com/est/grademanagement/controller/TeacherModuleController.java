package com.est.grademanagement.controller;

import com.est.grademanagement.dto.request.AssignTeacherModuleRequest;
import com.est.grademanagement.dto.request.UpdateTeacherModuleRequest;
import com.est.grademanagement.dto.response.TeacherModuleResponse;
import com.est.grademanagement.service.TeacherModuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/teacher-modules")
@RequiredArgsConstructor
@Tag(name = "Teacher Modules", description = "Assign modules and groups to teachers")
public class TeacherModuleController {

    private final TeacherModuleService teacherModuleService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Get all teacher-module assignments")
    public ResponseEntity<List<TeacherModuleResponse>> getAll() {
        return ResponseEntity.ok(teacherModuleService.getAll());
    }

    @GetMapping("/teacher/{teacherId}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Get all module assignments for a teacher")
    public ResponseEntity<List<TeacherModuleResponse>> getByTeacher(@PathVariable Long teacherId) {
        return ResponseEntity.ok(teacherModuleService.getByTeacher(teacherId));
    }

    @PostMapping
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Assign a module+group to a teacher")
    public ResponseEntity<TeacherModuleResponse> assign(@Valid @RequestBody AssignTeacherModuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(teacherModuleService.assign(request));
    }

    @PutMapping
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Update a module+group assignment for a teacher")
    public ResponseEntity<TeacherModuleResponse> update(@Valid @RequestBody UpdateTeacherModuleRequest request) {
        return ResponseEntity.ok(teacherModuleService.update(request));
    }

    @DeleteMapping
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Remove a module+group assignment from a teacher")
    public ResponseEntity<Void> unassign(
            @RequestParam Long teacherId,
            @RequestParam Long moduleId,
            @RequestParam Long groupId) {
        teacherModuleService.unassign(teacherId, moduleId, groupId);
        return ResponseEntity.noContent().build();
    }
}
