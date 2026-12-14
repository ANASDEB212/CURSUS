package com.est.grademanagement.controller;

import com.est.grademanagement.dto.request.AssignDepartmentHeadRequest;
import com.est.grademanagement.dto.request.CreateDepartmentRequest;
import com.est.grademanagement.dto.response.DepartmentResponse;
import com.est.grademanagement.dto.response.DepartmentSummaryResponse;
import com.est.grademanagement.service.DepartmentService;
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

@RestController
@RequestMapping("/api/departments")
@RequiredArgsConstructor
@Tag(name = "Departments", description = "Department (filière) management")
public class DepartmentController {

    private final DepartmentService departmentService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    public ResponseEntity<List<DepartmentResponse>> getAll() {
        return ResponseEntity.ok(departmentService.getAll());
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Get the department managed by the current head of department")
    public ResponseEntity<DepartmentResponse> getMyDepartment(Principal principal) {
        return ResponseEntity.ok(departmentService.getMyDepartment(principal.getName()));
    }

    @PostMapping
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Create department")
    public ResponseEntity<DepartmentResponse> create(@Valid @RequestBody CreateDepartmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(departmentService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<DepartmentResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody CreateDepartmentRequest request) {
        return ResponseEntity.ok(departmentService.update(id, request));
    }

    @PutMapping("/{id}/head-teacher")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Appoint a teacher as head of a department")
    public ResponseEntity<DepartmentResponse> assignHeadTeacher(
            @PathVariable Long id,
            @Valid @RequestBody AssignDepartmentHeadRequest request) {
        return ResponseEntity.ok(departmentService.assignHeadTeacher(id, request));
    }

    @DeleteMapping("/{id}/head-teacher")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Remove head teacher from department")
    public ResponseEntity<DepartmentResponse> removeHeadTeacher(@PathVariable Long id) {
        return ResponseEntity.ok(departmentService.removeHeadTeacher(id));
    }

    @GetMapping("/{id}/summary")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Get deletion summary for a department")
    public ResponseEntity<DepartmentSummaryResponse> getSummary(@PathVariable Long id) {
        return ResponseEntity.ok(departmentService.getSummary(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        departmentService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
