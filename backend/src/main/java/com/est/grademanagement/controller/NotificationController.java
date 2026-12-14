package com.est.grademanagement.controller;

import com.est.grademanagement.dto.response.NotificationResponse;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.NotificationType;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.UserRepository;
import com.est.grademanagement.service.NotificationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import com.est.grademanagement.service.NotificationSseService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationSseService sseService;
    private final UserRepository userRepository;

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal UserDetails userDetails) {
        Long userId = resolveUserId(userDetails.getUsername());
        return sseService.subscribe(userId);
    }

    @GetMapping("/me")
    public ResponseEntity<List<NotificationResponse>> getMyNotifications(
            @AuthenticationPrincipal UserDetails userDetails) {
        Long userId = resolveUserId(userDetails.getUsername());
        return ResponseEntity.ok(notificationService.getMyNotifications(userId));
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<Void> markRead(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long userId = resolveUserId(userDetails.getUsername());
        notificationService.markRead(id, userId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/read-all")
    public ResponseEntity<Void> markAllRead(@AuthenticationPrincipal UserDetails userDetails) {
        Long userId = resolveUserId(userDetails.getUsername());
        notificationService.markAllRead(userId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/me")
    public ResponseEntity<Void> clearAll(@AuthenticationPrincipal UserDetails userDetails) {
        Long userId = resolveUserId(userDetails.getUsername());
        notificationService.clearAll(userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/test")
    public ResponseEntity<Map<String, Object>> sendTestNotification(
            @AuthenticationPrincipal UserDetails userDetails) {
        Long userId = resolveUserId(userDetails.getUsername());
        User user = userRepository.findById(userId).orElseThrow();
        notificationService.send(user, NotificationType.GRADE_PERIOD_OPEN,
                "Test notification - " + LocalDateTime.now());
        List<NotificationResponse> notifs = notificationService.getMyNotifications(userId);
        boolean saved = notifs.stream().anyMatch(n -> n.getMessage().startsWith("Test notification"));
        return ResponseEntity.ok(Map.of(
                "userId", userId,
                "notificationSaved", saved,
                "totalNotifications", notifs.size(),
                "diagnostic", saved
                        ? "OK: mécanisme de notification fonctionnel"
                        : "ERREUR: notification non sauvegardée en base — vérifiez les logs backend"
        ));
    }

    private Long resolveUserId(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"))
                .getId();
    }
}
