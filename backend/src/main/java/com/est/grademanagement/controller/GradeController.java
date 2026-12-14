package com.est.grademanagement.controller;

import com.est.grademanagement.dto.request.CreateGradeRequest;
import com.est.grademanagement.dto.request.RetakeGradeRequest;
import com.est.grademanagement.dto.request.UpdateGradeRequest;
import com.est.grademanagement.dto.response.GradeResponse;
import com.est.grademanagement.service.GradeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/grades")
@RequiredArgsConstructor
@Tag(name = "Grades", description = "Grade entry and management")
public class GradeController {

    private final GradeService gradeService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ROLE_TEACHER','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Create or update a grade (CC/TP/EF) - auto-calculates NF")
    public ResponseEntity<GradeResponse> createOrUpdate(
            @Valid @RequestBody CreateGradeRequest request,
            @AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(gradeService.createOrUpdate(request, user.getUsername()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ROLE_TEACHER','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Update grade CC/TP/EF by grade ID - auto-recalculates NF")
    public ResponseEntity<GradeResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateGradeRequest request,
            @AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(gradeService.update(id, request, user.getUsername()));
    }

    @PostMapping("/{id}/retake")
    @PreAuthorize("hasAnyRole('ROLE_TEACHER','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Submit retake (rattrapage) grade - NF_final = min(10, max(NF_normal, retake))")
    public ResponseEntity<GradeResponse> submitRetake(
            @PathVariable Long id,
            @Valid @RequestBody RetakeGradeRequest request,
            @AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(gradeService.submitRetake(id, request, user.getUsername()));
    }

    @GetMapping("/student/{studentId}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT','ROLE_TEACHER','ROLE_STUDENT')")
    @Operation(summary = "Get all grades for a student")
    public ResponseEntity<List<GradeResponse>> getByStudent(@PathVariable Long studentId) {
        return ResponseEntity.ok(gradeService.getByStudent(studentId));
    }

    @GetMapping("/group/{groupId}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT','ROLE_TEACHER')")
    @Operation(summary = "Get all grades for a group")
    public ResponseEntity<List<GradeResponse>> getByGroup(@PathVariable Long groupId) {
        return ResponseEntity.ok(gradeService.getByGroup(groupId));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Delete a grade (admin only)")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails user) {
        gradeService.delete(id, user.getUsername());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/group/{groupId}/module/{moduleId}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Delete all grades for a module within a group (admin only)")
    public ResponseEntity<Void> deleteByGroupAndModule(
            @PathVariable Long groupId,
            @PathVariable Long moduleId,
            @AuthenticationPrincipal UserDetails user) {
        gradeService.deleteByGroupAndModule(groupId, moduleId, user.getUsername());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT','ROLE_TEACHER','ROLE_STUDENT')")
    public ResponseEntity<GradeResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(gradeService.getById(id));
    }
}
