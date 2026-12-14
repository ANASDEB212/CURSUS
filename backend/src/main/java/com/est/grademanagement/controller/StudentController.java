package com.est.grademanagement.controller;

import com.est.grademanagement.dto.request.CreateStudentRequest;
import com.est.grademanagement.dto.request.UpdateStudentRequest;
import com.est.grademanagement.dto.response.StudentResponse;
import com.est.grademanagement.dto.response.TranscriptResponse;
import com.est.grademanagement.service.StudentService;
import com.est.grademanagement.service.TranscriptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.PatchMapping;

@RestController
@RequestMapping("/api/students")
@RequiredArgsConstructor
@Tag(name = "Students", description = "Student management")
public class StudentController {

    private final StudentService studentService;
    private final TranscriptService transcriptService;

    @GetMapping("/me")
    @PreAuthorize("hasRole('ROLE_STUDENT')")
    @Operation(summary = "Get the student profile of the currently authenticated user")
    public ResponseEntity<StudentResponse> getMe(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(studentService.getByUsername(userDetails.getUsername()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT','ROLE_TEACHER')")
    @Operation(summary = "List all students")
    public ResponseEntity<List<StudentResponse>> getAll() {
        return ResponseEntity.ok(studentService.getAll());
    }

    @GetMapping("/department/{departmentId}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "List students by department")
    public ResponseEntity<List<StudentResponse>> getByDepartment(@PathVariable Long departmentId) {
        return ResponseEntity.ok(studentService.getByDepartment(departmentId));
    }

    @PostMapping
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Create a new student")
    public ResponseEntity<StudentResponse> create(@Valid @RequestBody CreateStudentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(studentService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Update student")
    public ResponseEntity<StudentResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateStudentRequest request) {
        return ResponseEntity.ok(studentService.update(id, request));
    }

    @PatchMapping("/{id}/enabled")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Enable or disable a student account")
    public ResponseEntity<StudentResponse> setEnabled(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> body) {
        return ResponseEntity.ok(studentService.setEnabled(id, Boolean.TRUE.equals(body.get("enabled"))));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Delete student")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        studentService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/group")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Change student group")
    public ResponseEntity<StudentResponse> changeGroup(
            @PathVariable Long id,
            @RequestBody Map<String, Long> body) {
        return ResponseEntity.ok(studentService.changeGroup(id, body.get("groupId")));
    }

    @GetMapping("/{id}/transcript")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT','ROLE_STUDENT')")
    @Operation(summary = "Get academic transcript for a student")
    public ResponseEntity<TranscriptResponse> getTranscript(@PathVariable Long id) {
        return ResponseEntity.ok(transcriptService.getTranscript(id));
    }
}
