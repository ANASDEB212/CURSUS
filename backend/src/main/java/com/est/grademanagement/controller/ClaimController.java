package com.est.grademanagement.controller;

import com.est.grademanagement.dto.request.ClaimRequest;
import com.est.grademanagement.dto.request.CreateClaimPeriodRequest;
import com.est.grademanagement.dto.request.ExtendClaimPeriodRequest;
import com.est.grademanagement.dto.request.HeadDecisionRequest;
import com.est.grademanagement.dto.request.TeacherReviewRequest;
import com.est.grademanagement.dto.response.ClaimPeriodResponse;
import com.est.grademanagement.dto.response.ClaimResponse;
import com.est.grademanagement.dto.response.ClaimStatsResponse;
import com.est.grademanagement.service.ClaimService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Claims", description = "Grade contestation workflow: Student → Teacher → Head")
public class ClaimController {

    private final ClaimService claimService;

    // ─── Student endpoints ────────────────────────────────

    @PostMapping("/api/claims")
    @PreAuthorize("hasRole('ROLE_STUDENT')")
    @Operation(summary = "Submit a grade claim")
    public ResponseEntity<ClaimResponse> submit(
            @Valid @RequestBody ClaimRequest request,
            @AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(claimService.submitClaim(user.getUsername(), request));
    }

    @GetMapping("/api/claims")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Get all claims (admin)")
    public ResponseEntity<List<ClaimResponse>> getAll() {
        return ResponseEntity.ok(claimService.getAllClaims());
    }

    @GetMapping("/api/claims/my")
    @PreAuthorize("hasRole('ROLE_STUDENT')")
    @Operation(summary = "Get my claims")
    public ResponseEntity<List<ClaimResponse>> getMyClaims(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(claimService.getMyClams(user.getUsername()));
    }

    @GetMapping("/api/claims/{id}")
    @PreAuthorize("hasAnyRole('ROLE_STUDENT','ROLE_TEACHER','ROLE_HEAD_OF_DEPARTMENT','ROLE_ADMIN')")
    @Operation(summary = "Get claim by ID")
    public ResponseEntity<ClaimResponse> getById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(claimService.getById(id, user.getUsername()));
    }

    @DeleteMapping("/api/claims/{id}")
    @PreAuthorize("hasRole('ROLE_STUDENT')")
    @Operation(summary = "Cancel a PENDING claim")
    public ResponseEntity<Void> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails user) {
        claimService.cancelClaim(id, user.getUsername());
        return ResponseEntity.noContent().build();
    }

    // ─── Teacher endpoints ────────────────────────────────

    @GetMapping("/api/claims/teacher/assigned")
    @PreAuthorize("hasAnyRole('ROLE_TEACHER','ROLE_HEAD_OF_DEPARTMENT','ROLE_ADMIN')")
    @Operation(summary = "Get UNDER_REVIEW claims assigned to the authenticated teacher")
    public ResponseEntity<List<ClaimResponse>> getAssigned(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(claimService.getClaimsForTeacher(user.getUsername()));
    }

    @GetMapping("/api/claims/module/{moduleId}")
    @PreAuthorize("hasAnyRole('ROLE_TEACHER','ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Get all claims for a module")
    public ResponseEntity<List<ClaimResponse>> getByModule(@PathVariable Long moduleId) {
        return ResponseEntity.ok(claimService.getByModule(moduleId));
    }

    @PutMapping("/api/claims/{id}/teacher-review")
    @PreAuthorize("hasAnyRole('ROLE_TEACHER','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Teacher responds to a claim (ACCEPTED/REJECTED)")
    public ResponseEntity<ClaimResponse> teacherReview(
            @PathVariable Long id,
            @Valid @RequestBody TeacherReviewRequest request,
            @AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(claimService.teacherReview(id, user.getUsername(), request));
    }

    // ─── Head of Department endpoints ─────────────────────

    @GetMapping("/api/claims/department/{deptId}")
    @PreAuthorize("hasAnyRole('ROLE_HEAD_OF_DEPARTMENT','ROLE_ADMIN')")
    @Operation(summary = "Get all claims in a department")
    public ResponseEntity<List<ClaimResponse>> getByDepartment(@PathVariable Long deptId) {
        return ResponseEntity.ok(claimService.getByDepartment(deptId));
    }

    @PutMapping("/api/claims/{id}/transmit")
    @PreAuthorize("hasAnyRole('ROLE_HEAD_OF_DEPARTMENT','ROLE_ADMIN')")
    @Operation(summary = "Chef de filière transmits a claim to the target teacher")
    public ResponseEntity<ClaimResponse> transmit(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(claimService.transmitClaim(id, user.getUsername()));
    }

    @GetMapping("/api/claims/stats/semester/{semesterId}")
    @PreAuthorize("hasAnyRole('ROLE_HEAD_OF_DEPARTMENT','ROLE_ADMIN')")
    @Operation(summary = "Claim statistics for a semester")
    public ResponseEntity<ClaimStatsResponse> getStats(@PathVariable Long semesterId) {
        return ResponseEntity.ok(claimService.getStatsBySemester(semesterId));
    }

    @GetMapping("/api/claims/stats/global")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Global claim statistics (counts by status)")
    public ResponseEntity<java.util.Map<String, Long>> getGlobalStats() {
        return ResponseEntity.ok(claimService.getGlobalStats());
    }

    // ─── Admin hard-delete ────────────────────────────────

    @DeleteMapping("/api/claims/admin/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Admin: hard-delete a claim by ID")
    public ResponseEntity<Void> adminDeleteClaim(@PathVariable Long id) {
        claimService.adminDeleteClaim(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/api/claims/admin")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Admin: hard-delete all claims")
    public ResponseEntity<Void> adminDeleteAllClaims() {
        claimService.adminDeleteAllClaims();
        return ResponseEntity.noContent().build();
    }

    // ─── Claim Periods ────────────────────────────────────

    @PostMapping("/api/claim-periods")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Create a claim period for a semester")
    public ResponseEntity<ClaimPeriodResponse> createPeriod(
            @Valid @RequestBody CreateClaimPeriodRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(claimService.createClaimPeriod(request));
    }

    @GetMapping("/api/claim-periods")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Get all claim periods")
    public ResponseEntity<List<ClaimPeriodResponse>> getAllPeriods() {
        return ResponseEntity.ok(claimService.getAllClaimPeriods());
    }

    @GetMapping("/api/claim-periods/active")
    @Operation(summary = "Get all currently active claim periods")
    public ResponseEntity<List<ClaimPeriodResponse>> getActivePeriods() {
        return ResponseEntity.ok(claimService.getActiveClaimPeriods());
    }

    @GetMapping("/api/claim-periods/semester/{semesterId}/retake-status")
    @Operation(summary = "Get retake claim period status for a semester: NONE | ACTIVE | CLOSED")
    public ResponseEntity<String> getRetakeStatus(@PathVariable Long semesterId) {
        return ResponseEntity.ok(claimService.getRetakeClaimStatus(semesterId));
    }

    @PutMapping("/api/claim-periods/{id}/close")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Close a claim period manually")
    public ResponseEntity<ClaimPeriodResponse> closePeriod(@PathVariable Long id) {
        return ResponseEntity.ok(claimService.closeClaimPeriod(id));
    }

    @PutMapping("/api/claim-periods/{id}/extend")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Extend (reopen) a claim period with new dates")
    public ResponseEntity<ClaimPeriodResponse> extendPeriod(
            @PathVariable Long id,
            @Valid @RequestBody ExtendClaimPeriodRequest request) {
        return ResponseEntity.ok(claimService.extendClaimPeriod(id, request));
    }

    @DeleteMapping("/api/claim-periods/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Delete a closed claim period (admin only)")
    public ResponseEntity<Void> deletePeriod(@PathVariable Long id) {
        claimService.deleteClaimPeriod(id);
        return ResponseEntity.noContent().build();
    }

}
