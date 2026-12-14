package com.est.grademanagement.controller;

import com.est.grademanagement.service.ExportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import static com.est.grademanagement.security.InternalIdentifiers.attachment;
import static com.est.grademanagement.security.InternalIdentifiers.visibleToCurrentUser;

@RestController
@RequestMapping("/api/export")
@RequiredArgsConstructor
@Tag(name = "Export", description = "Excel and PDF exports")
public class ExportController {

    private final ExportService exportService;

    @GetMapping("/teachers")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Export all teachers as Excel")
    public ResponseEntity<byte[]> exportTeachers() throws Exception {
        byte[] data = exportService.exportTeachersExcel();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"enseignants.xlsx\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }

    @GetMapping("/students")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Export students as Excel (filter by groupId or departmentId)")
    public ResponseEntity<byte[]> exportStudents(
            @RequestParam(required = false) Long groupId,
            @RequestParam(required = false) Long departmentId) throws Exception {

        byte[] data = exportService.exportStudentsExcel(groupId, departmentId);
        String filename = groupId != null ? "etudiants_groupe_" + groupId + ".xlsx"
                : departmentId != null ? "etudiants_filiere_" + departmentId + ".xlsx"
                : "etudiants.xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, attachment("etudiants.xlsx", filename))
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }

    @GetMapping("/grades/group/{groupId}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT','ROLE_TEACHER')")
    @Operation(summary = "Export group grades for a module as Excel")
    public ResponseEntity<byte[]> exportGroupGrades(
            @PathVariable Long groupId,
            @RequestParam Long moduleId) throws Exception {

        byte[] data = exportService.exportGroupGradesExcel(moduleId, groupId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        attachment("notes_groupe.xlsx", "notes_groupe_" + groupId + ".xlsx"))
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }

    @GetMapping("/deliberation/{deliberationId}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Export deliberation PV as PDF")
    public ResponseEntity<byte[]> exportDeliberationPdf(
            @PathVariable Long deliberationId) {

        byte[] data = exportService.exportDeliberationPdf(deliberationId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        attachment("pv_deliberation.pdf", "pv_deliberation_" + deliberationId + ".pdf"))
                .contentType(MediaType.APPLICATION_PDF)
                .body(data);
    }

    @GetMapping("/transcript/{studentId}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT','ROLE_STUDENT')")
    @Operation(summary = "Export student transcript as PDF")
    public ResponseEntity<byte[]> exportTranscriptPdf(
            @PathVariable Long studentId) {

        byte[] data = exportService.exportTranscriptPdf(studentId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        attachment("releve_notes.pdf", "releve_notes_" + studentId + ".pdf"))
                .contentType(MediaType.APPLICATION_PDF)
                .body(data);
    }

    @GetMapping("/transcript/{studentId}/semester/{semesterId}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT','ROLE_STUDENT')")
    @Operation(summary = "Export student transcript for a specific semester as PDF")
    public ResponseEntity<byte[]> exportTranscriptPdfBySemester(
            @PathVariable Long studentId,
            @PathVariable Long semesterId) {

        byte[] data = exportService.exportTranscriptPdfForSemester(studentId, semesterId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        attachment("releve_semestre.pdf", "releve_sem_" + semesterId + "_" + studentId + ".pdf"))
                .contentType(MediaType.APPLICATION_PDF)
                .body(data);
    }

    @GetMapping("/ranking/{departmentId}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Export department ranking for a semester as Excel")
    public ResponseEntity<byte[]> exportRankingExcel(
            @PathVariable Long departmentId,
            @RequestParam Long semesterId) throws Exception {

        byte[] data = exportService.exportRankingExcel(departmentId, semesterId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        attachment("classement_filiere.xlsx", "classement_dept_" + departmentId + ".xlsx"))
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }

    @GetMapping("/claims/{semesterId}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Export all claims for a semester as Excel")
    public ResponseEntity<byte[]> exportClaimsExcel(@PathVariable Long semesterId) throws Exception {
        byte[] data = exportService.exportClaimsExcel(semesterId, visibleToCurrentUser());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        attachment("reclamations_semestre.xlsx", "reclamations_sem_" + semesterId + ".xlsx"))
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }
}
