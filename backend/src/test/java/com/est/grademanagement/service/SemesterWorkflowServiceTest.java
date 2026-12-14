package com.est.grademanagement.service;

import com.est.grademanagement.entity.Claim;
import com.est.grademanagement.entity.ClaimPeriod;
import com.est.grademanagement.entity.GradePeriod;
import com.est.grademanagement.enums.ClaimStatus;
import com.est.grademanagement.enums.GradePeriodType;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.repository.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SemesterWorkflowServiceTest {
    @Test
    void deliberationRequiresBothClosedSessionsAndResolvedClaims() {
        var grades = mock(GradePeriodRepository.class);
        var periods = mock(ClaimPeriodRepository.class);
        var claims = mock(ClaimRepository.class);
        var workflow = new SemesterWorkflowService(mock(SemesterRepository.class), grades, periods,
                claims, mock(DeliberationRepository.class));
        Long semesterId = 12L;
        var yesterday = LocalDateTime.now().minusDays(1);
        var normal = ClaimPeriod.builder().type(GradePeriodType.NORMAL).openDate(yesterday).isActive(false).build();
        var retake = ClaimPeriod.builder().type(GradePeriodType.RETAKE).openDate(yesterday).isActive(true).build();
        for (var type : GradePeriodType.values()) {
            when(grades.findBySemesterIdAndType(semesterId, type)).thenReturn(Optional.of(
                    GradePeriod.builder().type(type).openDate(yesterday).isLocked(true).build()));
        }
        when(periods.findBySemesterId(semesterId)).thenReturn(List.of(normal));
        assertThrows(BusinessException.class, () -> workflow.requireReady(semesterId));
        when(periods.findBySemesterId(semesterId)).thenReturn(List.of(normal, retake));
        assertThrows(BusinessException.class, () -> workflow.requireReady(semesterId));
        retake.setIsActive(false);
        var claim = Claim.builder().claimPeriod(retake).status(ClaimStatus.UNDER_REVIEW).build();
        when(claims.findBySemesterId(semesterId)).thenReturn(List.of(claim));
        assertThrows(BusinessException.class, () -> workflow.requireReady(semesterId));
        claim.setStatus(ClaimStatus.CLOSED);
        assertDoesNotThrow(() -> workflow.requireReady(semesterId));
    }
}
