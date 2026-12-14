package com.est.grademanagement.service;

import com.est.grademanagement.entity.Semester;
import com.est.grademanagement.enums.ClaimStatus;
import com.est.grademanagement.enums.GradePeriodType;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.EnumSet;

@Service
@RequiredArgsConstructor
public class SemesterWorkflowService {
    private final SemesterRepository semesters;
    private final GradePeriodRepository gradePeriods;
    private final ClaimPeriodRepository claimPeriods;
    private final ClaimRepository claims;
    private final DeliberationRepository deliberations;

    public Semester lockSemester(Long id) {
        return semesters.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Semestre", id));
    }

    public void requireUnpublished(Semester semester) {
        if (semester.getResultsPublishedAt() != null) {
            throw new BusinessException("Les résultats de ce semestre ont déjà été publiés.");
        }
    }

    public void requireBeforeDeliberation(Semester semester) {
        requireUnpublished(semester);
        if (deliberations.existsBySemesterId(semester.getId())) {
            throw new BusinessException("La délibération de ce semestre a déjà commencé.");
        }
    }

    public void requireGradingClosed(Long semesterId, GradePeriodType type) {
        var period = gradePeriods.findBySemesterIdAndType(semesterId, type);
        if (period.isEmpty() || !Boolean.TRUE.equals(period.get().getIsLocked())
                || period.get().getOpenDate().isAfter(LocalDateTime.now())) {
            throw new BusinessException("Clôturez d’abord la saisie " + label(type) + " du semestre.");
        }
    }

    public void requireClaimsClosed(Long semesterId, GradePeriodType type) {
        var periods = claimPeriods.findBySemesterId(semesterId).stream()
                .filter(period -> period.getType() == type).toList();
        var now = LocalDateTime.now();
        if (periods.isEmpty() || periods.stream().anyMatch(period ->
                Boolean.TRUE.equals(period.getIsActive()) || period.getOpenDate().isAfter(now))) {
            throw new BusinessException("Ouvrez puis clôturez les réclamations de la session " + label(type) + ".");
        }
        var unresolved = EnumSet.of(ClaimStatus.PENDING, ClaimStatus.UNDER_REVIEW,
                ClaimStatus.ACCEPTED, ClaimStatus.CONFIRMED);
        if (claims.findBySemesterId(semesterId).stream().anyMatch(claim ->
                unresolved.contains(claim.getStatus()) &&
                        (claim.getClaimPeriod() == null || claim.getClaimPeriod().getType() == type))) {
            throw new BusinessException("Traitez les réclamations restantes de la session " + label(type) + ".");
        }
    }

    public void requireReady(Long semesterId) {
        requireGradingClosed(semesterId, GradePeriodType.NORMAL);
        requireClaimsClosed(semesterId, GradePeriodType.NORMAL);
        requireGradingClosed(semesterId, GradePeriodType.RETAKE);
        requireClaimsClosed(semesterId, GradePeriodType.RETAKE);
    }

    private String label(GradePeriodType type) {
        return type == GradePeriodType.NORMAL ? "normale" : "de rattrapage";
    }
}
