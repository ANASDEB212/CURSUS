package com.est.grademanagement.service;

import com.est.grademanagement.entity.User;
import org.springframework.mail.MailException;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class PasswordResetService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    private record TokenEntry(String username, Instant expiresAt) {}

    private final Map<String, TokenEntry> tokenStore = new ConcurrentHashMap<>();

    private static final long TOKEN_TTL_SECONDS = 3600; // 1 hour

    public void requestReset(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null || !Boolean.TRUE.equals(user.getEnabled())) return;

        String token = UUID.randomUUID().toString();
        Instant now = Instant.now();
        tokenStore.entrySet().removeIf(e -> !e.getValue().expiresAt().isAfter(now));
        tokenStore.put(token, new TokenEntry(user.getUsername(), now.plusSeconds(TOKEN_TTL_SECONDS)));
        try {
            emailService.sendPasswordResetCode(email, token);
        } catch (MailException ex) {
            tokenStore.remove(token);
            log.warn("Password reset email could not be sent");
        }
    }

    /**
     * Validates the token and sets the new password.
     */
    @Transactional
    public void confirmReset(String token, String newPassword) {
        TokenEntry entry = tokenStore.remove(token);
        if (entry == null || Instant.now().isAfter(entry.expiresAt())) {
            throw new BusinessException("Invalid or expired reset token");
        }

        User user = userRepository.findByUsername(entry.username())
                .orElseThrow(() -> new BusinessException("User not found"));

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }
}
