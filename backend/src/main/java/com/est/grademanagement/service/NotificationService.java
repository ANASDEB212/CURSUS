package com.est.grademanagement.service;

import com.est.grademanagement.dto.response.NotificationResponse;
import com.est.grademanagement.entity.Notification;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.NotificationType;
import com.est.grademanagement.repository.NotificationRepository;
import com.est.grademanagement.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final NotificationSseService sseService;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void send(User user, NotificationType type, String message) {
        try {
            User managed = userRepository.findById(user.getId())
                    .orElseThrow(() -> new RuntimeException("User not found: " + user.getId()));

            Notification notification = Notification.builder()
                    .user(managed)
                    .type(type)
                    .message(message)
                    .build();
            notificationRepository.save(notification);

            Long userId = managed.getId();
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sseService.pushToUser(userId);
                }
            });
        } catch (Exception e) {
            log.error("Failed to send notification to user {}: {}", user.getId(), e.getMessage(), e);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void sendBatch(List<User> users, NotificationType type, String message) {
        if (users == null || users.isEmpty()) return;
        List<Notification> notifications = new ArrayList<>();
        List<Long> userIds = new ArrayList<>();
        for (User u : users) {
            notifications.add(Notification.builder().user(u).type(type).message(message).build());
            userIds.add(u.getId());
        }
        notificationRepository.saveAll(notifications);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                userIds.forEach(sseService::pushToUser);
            }
        });
    }

    public List<NotificationResponse> getMyNotifications(Long userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream().map(n -> NotificationResponse.builder()
                        .id(n.getId())
                        .type(n.getType())
                        .message(n.getMessage())
                        .isRead(n.getIsRead())
                        .createdAt(n.getCreatedAt())
                        .build())
                .toList();
    }

    @Transactional
    public void markRead(Long notificationId, Long userId) {
        Notification n = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new com.est.grademanagement.exception.ResourceNotFoundException("Notification", notificationId));
        if (!n.getUser().getId().equals(userId)) {
            throw new com.est.grademanagement.exception.BusinessException("Not your notification");
        }
        n.setIsRead(true);
        notificationRepository.save(n);
    }

    @Transactional
    public void markAllRead(Long userId) {
        notificationRepository.markAllReadByUserId(userId);
    }

    @Transactional
    public void clearAll(Long userId) {
        notificationRepository.deleteAllByUserId(userId);
    }
}
