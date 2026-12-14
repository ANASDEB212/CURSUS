package com.est.grademanagement.controller;

import com.est.grademanagement.dto.response.StudentImportResultResponse;
import com.est.grademanagement.service.StudentImportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/students")
@RequiredArgsConstructor
@Tag(name = "Student Import", description = "Excel template download and bulk student import")
public class StudentImportController {

    private final StudentImportService studentImportService;

    @GetMapping("/import/template")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Download blank Excel template for bulk student import (max 150)")
    public ResponseEntity<byte[]> getTemplate() {
        byte[] template = studentImportService.generateTemplate();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"student-import-template.xlsx\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(template);
    }

    @PostMapping(value = "/import/excel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Import students from Excel file (max 150 rows)")
    public ResponseEntity<StudentImportResultResponse> importStudents(
            @RequestParam("file") MultipartFile file,
            @RequestParam("groupId") Long groupId,
            @RequestParam(value = "academicYearId", required = false) Long academicYearId) {
        return ResponseEntity.ok(
                studentImportService.importStudents(file, groupId, academicYearId));
    }
}
