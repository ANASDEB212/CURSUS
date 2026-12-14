package com.est.grademanagement.controller;

import com.est.grademanagement.dto.response.stats.DepartmentStatsResponse;
import com.est.grademanagement.dto.response.stats.ModuleStatsResponse;
import com.est.grademanagement.dto.response.stats.SemesterStatsResponse;
import com.est.grademanagement.service.StatisticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
@Tag(name = "Statistics", description = "Grade and deliberation statistics")
public class StatisticsController {

    private final StatisticsService statisticsService;

    @GetMapping("/department/{id}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Get department-level statistics")
    public ResponseEntity<DepartmentStatsResponse> getDepartmentStats(@PathVariable Long id) {
        return ResponseEntity.ok(statisticsService.getDepartmentStats(id));
    }

    @GetMapping("/module/{id}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT','ROLE_TEACHER')")
    @Operation(summary = "Get module-level statistics")
    public ResponseEntity<ModuleStatsResponse> getModuleStats(@PathVariable Long id) {
        return ResponseEntity.ok(statisticsService.getModuleStats(id));
    }

    @GetMapping("/semester/{id}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Get semester-level statistics")
    public ResponseEntity<SemesterStatsResponse> getSemesterStats(@PathVariable Long id) {
        return ResponseEntity.ok(statisticsService.getSemesterStats(id));
    }
}
