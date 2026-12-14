package com.est.grademanagement.controller;

import com.est.grademanagement.dto.request.AddPrerequisiteRequest;
import com.est.grademanagement.dto.request.CreateModuleRequest;
import com.est.grademanagement.dto.response.ModuleResponse;
import com.est.grademanagement.dto.response.PrerequisiteResponse;
import com.est.grademanagement.service.ModuleService;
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
@RequestMapping("/api/modules")
@RequiredArgsConstructor
@Tag(name = "Modules", description = "Module management")
public class ModuleController {

    private final ModuleService moduleService;

    @GetMapping
    @Operation(summary = "List all modules")
    public ResponseEntity<List<ModuleResponse>> getAll() {
        return ResponseEntity.ok(moduleService.getAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ModuleResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(moduleService.getById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Create module")
    public ResponseEntity<ModuleResponse> create(@Valid @RequestBody CreateModuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(moduleService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<ModuleResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody CreateModuleRequest request) {
        return ResponseEntity.ok(moduleService.update(id, request));
    }

    @GetMapping("/{id}/prerequisites")
    @Operation(summary = "List prerequisites for a module")
    public ResponseEntity<List<PrerequisiteResponse>> getPrerequisites(@PathVariable Long id) {
        return ResponseEntity.ok(moduleService.getPrerequisites(id));
    }

    @PostMapping("/{id}/prerequisites")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @Operation(summary = "Add a prerequisite to a module")
    public ResponseEntity<PrerequisiteResponse> addPrerequisite(
            @PathVariable Long id,
            @Valid @RequestBody AddPrerequisiteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(moduleService.addPrerequisite(id, request));
    }
}
