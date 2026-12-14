package com.est.grademanagement.config;

import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.Role;
import com.est.grademanagement.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;

    @Value("${BOOTSTRAP_ADMIN_USERNAME:}")
    private String adminUsername;

    @Value("${BOOTSTRAP_ADMIN_EMAIL:}")
    private String adminEmail;

    @Value("${BOOTSTRAP_ADMIN_PASSWORD:}")
    private String adminPassword;

    @Override
    public void run(ApplicationArguments args) {
        fixNotificationTypeColumn();
        allowSemestersWithoutDepartment();

        if (!adminUsername.isBlank() && !adminEmail.isBlank() && !adminPassword.isBlank()
                && !userRepository.existsByUsername(adminUsername)) {
            User admin = User.builder()
                    .username(adminUsername)
                    .email(adminEmail)
                    .password(passwordEncoder.encode(adminPassword))
                    .role(Role.ROLE_ADMIN)
                    .enabled(true)
                    .build();
            userRepository.save(admin);
            log.info("Configured bootstrap administrator created");
        }
    }

    private void allowSemestersWithoutDepartment() {
        Integer requiredLegacyColumn = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'semesters'
                  AND COLUMN_NAME = 'department_id' AND IS_NULLABLE = 'NO'
                """, Integer.class);
        if (Integer.valueOf(1).equals(requiredLegacyColumn)) {
            jdbcTemplate.execute("ALTER TABLE semesters MODIFY COLUMN department_id BIGINT NULL");
            log.info("Migration: semesters.department_id is now optional");
        }
    }

    private void fixNotificationTypeColumn() {
        try {
            String dataType = jdbcTemplate.queryForObject(
                "SELECT DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS " +
                "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'notifications' AND COLUMN_NAME = 'type'",
                String.class
            );
            if ("enum".equalsIgnoreCase(dataType)) {
                jdbcTemplate.execute("ALTER TABLE notifications MODIFY COLUMN type VARCHAR(50) NOT NULL");
                log.info("Migration: notifications.type column converted from ENUM to VARCHAR(50)");
            }
        } catch (Exception e) {
            log.error("Migration fixNotificationTypeColumn failed: {}", e.getMessage());
        }
    }
}
