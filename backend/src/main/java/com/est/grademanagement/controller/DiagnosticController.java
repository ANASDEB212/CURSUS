package com.est.grademanagement.controller;

import com.est.grademanagement.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/diagnostic")
@RequiredArgsConstructor
public class DiagnosticController {

    private final EmailService emailService;

    @PostMapping("/test-email")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<Map<String, String>> testEmail(@RequestBody Map<String, String> body) {
        String to = body.getOrDefault("to", "");
        if (to.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Champ 'to' requis"));
        }
        try {
            String result = emailService.testSend(to);
            return ResponseEntity.ok(Map.of("success", result));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getClass().getSimpleName() + ": " + e.getMessage()));
        }
    }
}
