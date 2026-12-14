package com.est.grademanagement.controller;

import com.est.grademanagement.security.InternalIdentifiers;
import com.est.grademanagement.dto.response.DeliberationPVResponse;
import com.est.grademanagement.dto.response.DeliberationResponse;
import com.est.grademanagement.dto.response.SemesterDeliberationSummary;
import com.est.grademanagement.service.DeliberationService;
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

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/deliberations")
@RequiredArgsConstructor
@Tag(name = "Deliberations", description = "Deliberation processing and results")
public class DeliberationController {

    private final DeliberationService deliberationService;

    @PostMapping("/semester/{semesterId}")
    @PreAuthorize("hasRole('ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Launch semester deliberation for the head's department")
    public ResponseEntity<SemesterDeliberationSummary> process(
            @PathVariable Long semesterId,
            @AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(deliberationService.processDeliberation(semesterId, user.getUsername()));
    }

    @PutMapping("/{id}/validate")
    @PreAuthorize("hasRole('ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Validate and lock a deliberation in the head's department")
    public ResponseEntity<DeliberationResponse> validate(@PathVariable Long id) {
        return ResponseEntity.ok(deliberationService.validateDeliberation(id));
    }

    @GetMapping("/semester/{semesterId}/results")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Get all deliberation results for a semester")
    public ResponseEntity<List<DeliberationResponse>> getBySemester(@PathVariable Long semesterId) {
        return ResponseEntity.ok(deliberationService.getBySemester(semesterId));
    }

    @GetMapping("/student/{studentId}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT','ROLE_TEACHER','ROLE_STUDENT')")
    @Operation(summary = "Get all deliberations for a student")
    public ResponseEntity<List<DeliberationResponse>> getByStudent(@PathVariable Long studentId) {
        return ResponseEntity.ok(deliberationService.getByStudent(studentId));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT','ROLE_TEACHER','ROLE_STUDENT')")
    @Operation(summary = "Get a single deliberation with grades detail")
    public ResponseEntity<DeliberationResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(deliberationService.getById(id));
    }

    @PostMapping("/{id}/generate-pv")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Generate and lock PV (Procès-Verbal) for a deliberation")
    public ResponseEntity<DeliberationPVResponse> generatePV(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(deliberationService.generatePV(id, user.getUsername()));
    }

    @GetMapping("/{id}/pv")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT','ROLE_TEACHER','ROLE_STUDENT')")
    @Operation(summary = "Get PV metadata (JSON snapshot + hash)")
    public ResponseEntity<DeliberationPVResponse> getPV(@PathVariable Long id) {
        return ResponseEntity.ok(deliberationService.getPV(id));
    }

    @PutMapping("/semester/{semesterId}/validate-all")
    @PreAuthorize("hasRole('ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Validate all deliberations for the head's department")
    public ResponseEntity<Void> validateAll(
            @PathVariable Long semesterId,
            @AuthenticationPrincipal UserDetails user) {
        deliberationService.validateAllBySemester(semesterId, user.getUsername());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/semester/{semesterId}/publication")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    public Map<String, Object> publicationStatus(@PathVariable Long semesterId) {
        return deliberationService.publicationStatus(semesterId);
    }

    @PutMapping("/semester/{semesterId}/publish")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<Void> publish(@PathVariable Long semesterId) {
        deliberationService.publish(semesterId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Delete a single deliberation (and its PV if any)")
    public ResponseEntity<Void> deleteOne(@PathVariable Long id) {
        deliberationService.deleteDeliberation(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/semester/{semesterId}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Delete all deliberations for a semester")
    public ResponseEntity<Void> deleteAllBySemester(@PathVariable Long semesterId) {
        deliberationService.deleteAllBySemester(semesterId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/pv/pdf")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT','ROLE_TEACHER','ROLE_STUDENT')")
    @Operation(summary = "Download PV as PDF")
    public ResponseEntity<byte[]> getPVPdf(@PathVariable Long id) {
        byte[] pdf = deliberationService.generatePVPdf(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        InternalIdentifiers.attachment("deliberation-pv.pdf", "deliberation-pv-" + id + ".pdf"))
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
