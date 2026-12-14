package com.est.grademanagement.controller;

import com.est.grademanagement.dto.response.RankingEntry;
import com.est.grademanagement.service.RankingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rankings")
@RequiredArgsConstructor
@Tag(name = "Rankings", description = "Student ranking by department or group")
public class RankingController {

    private final RankingService rankingService;

    @GetMapping("/department/{departmentId}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT')")
    @Operation(summary = "Rank students in a department for a given semester")
    public ResponseEntity<List<RankingEntry>> rankByDepartment(
            @PathVariable Long departmentId,
            @RequestParam Long semesterId) {
        return ResponseEntity.ok(rankingService.getRankingByDepartment(departmentId, semesterId));
    }

    @GetMapping("/group/{groupId}")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN','ROLE_HEAD_OF_DEPARTMENT','ROLE_TEACHER')")
    @Operation(summary = "Rank students in a group for a given semester")
    public ResponseEntity<List<RankingEntry>> rankByGroup(
            @PathVariable Long groupId,
            @RequestParam Long semesterId) {
        return ResponseEntity.ok(rankingService.getRankingByGroup(groupId, semesterId));
    }
}
