package com.est.grademanagement.controller;

import com.est.grademanagement.dto.response.StudentImportResultResponse;
import com.est.grademanagement.service.TeacherImportService;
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
@RequestMapping("/api/teachers")
@RequiredArgsConstructor
@Tag(name = "Teacher Import", description = "Excel template download and bulk teacher import")
public class TeacherImportController {

    private final TeacherImportService teacherImportService;

    @GetMapping("/import/template")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Download blank Excel template for bulk teacher import (max 150)")
    public ResponseEntity<byte[]> getTemplate() {
        byte[] template = teacherImportService.generateTemplate();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"teacher-import-template.xlsx\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(template);
    }

    @PostMapping(value = "/import/excel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Import teachers from Excel file (max 150 rows)")
    public ResponseEntity<StudentImportResultResponse> importTeachers(
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(teacherImportService.importTeachers(file));
    }
}
