package com.est.grademanagement.controller;

import com.est.grademanagement.dto.response.ImportResultResponse;
import com.est.grademanagement.service.GradeImportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/grades")
@RequiredArgsConstructor
@Tag(name = "Grade Import", description = "Excel import and template")
public class GradeImportController {

    private final GradeImportService gradeImportService;

    @PostMapping(value = "/import/excel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ROLE_TEACHER','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Import grades from Excel (CNE | Nom | Prénom | CC | TP? | EF)")
    public ResponseEntity<ImportResultResponse> importGrades(
            @RequestParam("file") MultipartFile file,
            @RequestParam("moduleId") Long moduleId,
            @RequestParam("groupId") Long groupId,
            @AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(
                gradeImportService.importGrades(file, moduleId, groupId, user.getUsername()));
    }

    @PostMapping(value = "/retake/import/excel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ROLE_TEACHER','ROLE_HEAD_OF_DEPARTMENT')")
    public ResponseEntity<ImportResultResponse> importRetakes(
            @RequestParam("file") MultipartFile file,
            @RequestParam("moduleId") Long moduleId,
            @RequestParam("groupId") Long groupId,
            @AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(gradeImportService.importRetakes(file, moduleId, groupId, user.getUsername()));
    }

    @GetMapping("/retake/import/template")
    @PreAuthorize("hasAnyRole('ROLE_TEACHER','ROLE_HEAD_OF_DEPARTMENT')")
    public ResponseEntity<byte[]> getRetakeTemplate(
            @RequestParam("moduleId") Long moduleId,
            @RequestParam("groupId") Long groupId,
            @AuthenticationPrincipal UserDetails user) {
        byte[] template = gradeImportService.generateRetakeTemplate(moduleId, groupId, user.getUsername());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"modele-rattrapage.xlsx\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(template);
    }

    @GetMapping("/import/template")
    @PreAuthorize("hasAnyRole('ROLE_TEACHER','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Download blank Excel template pre-filled with student CNEs for a group")
    public ResponseEntity<byte[]> getTemplate(
            @RequestParam("moduleId") Long moduleId,
            @RequestParam("groupId") Long groupId,
            @AuthenticationPrincipal UserDetails user) {
        byte[] template = gradeImportService.generateTemplate(moduleId, groupId, user.getUsername());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"modele-notes.xlsx\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(template);
    }
}
