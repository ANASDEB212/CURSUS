package com.est.grademanagement.scheduler;

import com.est.grademanagement.repository.GradePeriodRepository;
import com.est.grademanagement.service.ClaimService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class GradePeriodScheduler {

    private final GradePeriodRepository gradePeriodRepository;
    private final ClaimService claimService;

    /**
     * Automatically lock grade periods whose close_date has passed.
     * Runs every hour.
     */
    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void autoLockExpiredGradePeriods() {
        LocalDateTime now = LocalDateTime.now();
        int locked = 0;

        for (var period : gradePeriodRepository.findAll()) {
            if (Boolean.FALSE.equals(period.getIsLocked())
                    && period.getCloseDate() != null
                    && now.isAfter(period.getCloseDate())) {
                period.setIsLocked(true);
                gradePeriodRepository.save(period);
                locked++;
                log.info("Auto-locked grade period {} for semester {} [{}] (expired at {})",
                        period.getId(), period.getSemester().getName(), period.getType(), period.getCloseDate());
            }
        }

        if (locked > 0) {
            log.info("Auto-locked {} grade period(s)", locked);
        }
    }

    /**
     * Close expired claims. Delegated to ClaimService which owns the logic.
     * Runs daily at 02:00 (defined in ClaimService via @Scheduled).
     * This scheduler handles the grade-period-specific auto-lock only.
     */
}
