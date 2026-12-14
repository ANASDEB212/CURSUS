package com.est.grademanagement.controller;

import com.est.grademanagement.dto.request.CreateGroupRequest;
import com.est.grademanagement.dto.response.GroupResponse;
import com.est.grademanagement.dto.response.GroupSummaryResponse;
import com.est.grademanagement.service.GroupService;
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
@RequestMapping("/api/groups")
@RequiredArgsConstructor
@Tag(name = "Groups", description = "Student group management")
public class GroupController {

    private final GroupService groupService;

    @GetMapping
    @Operation(summary = "List all groups")
    public ResponseEntity<List<GroupResponse>> getAll() {
        return ResponseEntity.ok(groupService.getAll());
    }

    @GetMapping("/department/{departmentId}")
    @Operation(summary = "List groups by department")
    public ResponseEntity<List<GroupResponse>> getByDepartment(@PathVariable Long departmentId) {
        return ResponseEntity.ok(groupService.getByDepartment(departmentId));
    }

    @PostMapping
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Create a new group")
    public ResponseEntity<GroupResponse> create(@Valid @RequestBody CreateGroupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(groupService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Update group name")
    public ResponseEntity<GroupResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody CreateGroupRequest request) {
        return ResponseEntity.ok(groupService.update(id, request));
    }

    @GetMapping("/{id}/summary")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Get deletion summary for a group")
    public ResponseEntity<GroupSummaryResponse> getSummary(@PathVariable Long id) {
        return ResponseEntity.ok(groupService.getSummary(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Delete a group and all related data")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        groupService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
