package com.est.grademanagement.controller;

import com.est.grademanagement.dto.request.CreateTeacherRequest;
import com.est.grademanagement.dto.request.UpdateTeacherRequest;
import com.est.grademanagement.dto.response.TeacherModuleResponse;
import com.est.grademanagement.dto.response.TeacherResponse;
import com.est.grademanagement.dto.response.TeacherSummaryResponse;
import com.est.grademanagement.service.TeacherService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/teachers")
@RequiredArgsConstructor
@Tag(name = "Teachers", description = "Teacher management")
public class TeacherController {

    private final TeacherService teacherService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "List all teachers")
    public ResponseEntity<List<TeacherResponse>> getAll() {
        return ResponseEntity.ok(teacherService.getAll());
    }

    @GetMapping("/me/modules")
    @PreAuthorize("hasAnyRole('ROLE_TEACHER','ROLE_HEAD_OF_DEPARTMENT','ROLE_ADMIN')")
    @Operation(summary = "Get modules assigned to the current teacher")
    public ResponseEntity<List<TeacherModuleResponse>> getMyModules(Principal principal) {
        return ResponseEntity.ok(teacherService.getMyModules(principal.getName()));
    }

    @PostMapping
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Create a new teacher")
    public ResponseEntity<TeacherResponse> create(@Valid @RequestBody CreateTeacherRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(teacherService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Update teacher profile")
    public ResponseEntity<TeacherResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTeacherRequest request) {
        return ResponseEntity.ok(teacherService.update(id, request));
    }

    @PatchMapping("/{id}/enabled")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Enable or disable a teacher account")
    public ResponseEntity<TeacherResponse> setEnabled(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> body) {
        return ResponseEntity.ok(teacherService.setEnabled(id, Boolean.TRUE.equals(body.get("enabled"))));
    }

    @GetMapping("/{id}/summary")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Get deletion summary for a teacher")
    public ResponseEntity<TeacherSummaryResponse> getSummary(@PathVariable Long id) {
        return ResponseEntity.ok(teacherService.getSummary(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Delete teacher and all related data")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        teacherService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
