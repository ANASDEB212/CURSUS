package com.est.grademanagement.controller;

import com.est.grademanagement.dto.request.CreateAcademicYearRequest;
import com.est.grademanagement.dto.response.AcademicYearResponse;
import com.est.grademanagement.dto.response.AcademicYearSummaryResponse;
import com.est.grademanagement.service.AcademicYearService;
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
@RequestMapping("/api/academic-years")
@RequiredArgsConstructor
@Tag(name = "Academic Years", description = "Academic year management")
public class AcademicYearController {

    private final AcademicYearService academicYearService;

    @GetMapping
    @Operation(summary = "List all academic years")
    public ResponseEntity<List<AcademicYearResponse>> getAll() {
        return ResponseEntity.ok(academicYearService.getAll());
    }

    @PostMapping
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Create a new academic year")
    public ResponseEntity<AcademicYearResponse> create(
            @Valid @RequestBody CreateAcademicYearRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(academicYearService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Update an academic year (label, dates)")
    public ResponseEntity<AcademicYearResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody CreateAcademicYearRequest request) {
        return ResponseEntity.ok(academicYearService.update(id, request));
    }

    @PutMapping("/{id}/activate")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Set an academic year as current (archives all others)")
    public ResponseEntity<AcademicYearResponse> activate(@PathVariable Long id) {
        return ResponseEntity.ok(academicYearService.activate(id));
    }

    @GetMapping("/{id}/summary")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Get deletion summary for an academic year")
    public ResponseEntity<AcademicYearSummaryResponse> getSummary(@PathVariable Long id) {
        return ResponseEntity.ok(academicYearService.getSummary(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Delete an academic year and all related data")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        academicYearService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
