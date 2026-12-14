package com.est.grademanagement.controller;

import com.est.grademanagement.dto.request.CreateSemesterRequest;
import com.est.grademanagement.dto.response.SemesterResponse;
import com.est.grademanagement.dto.response.SemesterSummaryResponse;
import com.est.grademanagement.service.SemesterService;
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
@RequestMapping("/api/semesters")
@RequiredArgsConstructor
@Tag(name = "Semesters", description = "Semester management")
public class SemesterController {

    private final SemesterService semesterService;

    @GetMapping
    @Operation(summary = "List all semesters")
    public ResponseEntity<List<SemesterResponse>> getAll() {
        return ResponseEntity.ok(semesterService.getAll());
    }

    @PostMapping
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Create a new semester")
    public ResponseEntity<SemesterResponse> create(@Valid @RequestBody CreateSemesterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(semesterService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Update semester")
    public ResponseEntity<SemesterResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody CreateSemesterRequest request) {
        return ResponseEntity.ok(semesterService.update(id, request));
    }

    @GetMapping("/{id}/summary")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Get deletion summary for a semester")
    public ResponseEntity<SemesterSummaryResponse> getSummary(@PathVariable Long id) {
        return ResponseEntity.ok(semesterService.getSummary(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Delete a semester and all related data")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        semesterService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
