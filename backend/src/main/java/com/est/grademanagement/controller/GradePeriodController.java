package com.est.grademanagement.controller;

import com.est.grademanagement.dto.request.CreateGradePeriodRequest;
import com.est.grademanagement.dto.request.ExtendGradePeriodRequest;
import com.est.grademanagement.dto.response.GradePeriodResponse;
import com.est.grademanagement.service.GradePeriodService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/grade-periods")
@RequiredArgsConstructor
@Tag(name = "Grade Periods", description = "Control when grades can be entered")
public class GradePeriodController {

    private final GradePeriodService gradePeriodService;

    @PostMapping
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Create a grade entry period for a module")
    public ResponseEntity<GradePeriodResponse> create(@Valid @RequestBody CreateGradePeriodRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(gradePeriodService.create(request));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_TEACHER','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Get all grade periods")
    public ResponseEntity<List<GradePeriodResponse>> getAll() {
        return ResponseEntity.ok(gradePeriodService.getAll());
    }

    @GetMapping("/active")
    @Operation(summary = "Get all currently open (unlocked) grade periods")
    public ResponseEntity<List<GradePeriodResponse>> getActive() {
        return ResponseEntity.ok(gradePeriodService.getActive());
    }

    @GetMapping("/has-closed")
    @Operation(summary = "Returns true if at least one grade period has been locked (claims are accessible)")
    public ResponseEntity<Boolean> hasClosed() {
        return ResponseEntity.ok(gradePeriodService.hasClosedPeriod());
    }

    @GetMapping("/{id}")
    public ResponseEntity<GradePeriodResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(gradePeriodService.getById(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Delete a grade period")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        gradePeriodService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/lock")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Lock a grade period — grades can no longer be entered")
    public ResponseEntity<GradePeriodResponse> lock(@PathVariable Long id) {
        return ResponseEntity.ok(gradePeriodService.lock(id));
    }

    @PutMapping("/{id}/unlock")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Unlock a locked grade period")
    public ResponseEntity<GradePeriodResponse> unlock(@PathVariable Long id) {
        return ResponseEntity.ok(gradePeriodService.unlock(id));
    }

    @PutMapping("/{id}/extend")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Extend an expired grade period with new dates and unlock it")
    public ResponseEntity<GradePeriodResponse> extend(
            @PathVariable Long id,
            @Valid @RequestBody ExtendGradePeriodRequest request) {
        return ResponseEntity.ok(gradePeriodService.extend(id, request));
    }

    @GetMapping("/{id}/debug-notifications")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Diagnostique: modules et enseignants qui seraient notifiés pour cette période")
    public ResponseEntity<Map<String, Object>> debugNotifications(@PathVariable Long id) {
        return ResponseEntity.ok(gradePeriodService.debugNotifications(id));
    }
}
