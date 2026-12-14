package com.est.grademanagement.service;

import com.est.grademanagement.dto.response.RankingEntry;
import com.est.grademanagement.entity.Deliberation;
import com.est.grademanagement.enums.DeliberationStatus;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.DeliberationRepository;
import com.est.grademanagement.repository.DepartmentRepository;
import com.est.grademanagement.repository.SemesterRepository;
import com.est.grademanagement.repository.StudentGroupRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RankingService {

    private final DeliberationRepository deliberationRepository;
    private final DepartmentRepository departmentRepository;
    private final SemesterRepository semesterRepository;
    private final StudentGroupRepository groupRepository;

    /**
     * Rank all students in a department for a given semester.
     */
    public List<RankingEntry> getRankingByDepartment(Long departmentId, Long semesterId) {
        departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Department", departmentId));
        semesterRepository.findById(semesterId)
                .orElseThrow(() -> new ResourceNotFoundException("Semester", semesterId));

        List<Deliberation> deptDelibs = deliberationRepository.findBySemesterIdWithStudentGroup(semesterId).stream()
                .filter(d -> d.getStudent().getGroup() != null
                          && d.getStudent().getGroup().getDepartment().getId().equals(departmentId))
                .toList();
        boolean allValidated = !deptDelibs.isEmpty() && deptDelibs.stream()
                .allMatch(d -> d.getStatus() == DeliberationStatus.VALIDATED
                            || d.getStatus() == DeliberationStatus.LOCKED);
        if (!allValidated) {
            throw new BusinessException(
                    "Le classement n'est pas disponible : toutes les délibérations de la filière doivent être validées.",
                    HttpStatus.FORBIDDEN);
        }

        List<Deliberation> delibs = deptDelibs.stream()
                .filter(d -> d.getSemesterAverage() != null)
                .sorted(Comparator.comparing(Deliberation::getSemesterAverage).reversed())
                .toList();

        return buildRanking(delibs);
    }

    /**
     * Rank students in a specific group for a given semester.
     */
    public List<RankingEntry> getRankingByGroup(Long groupId, Long semesterId) {
        groupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group", groupId));

        checkDeliberationValidated(semesterId);

        List<Deliberation> delibs = deliberationRepository.findBySemesterIdWithStudentGroup(semesterId).stream()
                .filter(d -> d.getStudent().getGroup() != null
                          && d.getStudent().getGroup().getId().equals(groupId))
                .filter(d -> d.getSemesterAverage() != null)
                .sorted(Comparator.comparing(Deliberation::getSemesterAverage).reversed())
                .toList();

        return buildRanking(delibs);
    }

    private void checkDeliberationValidated(Long semesterId) {
        boolean done = deliberationRepository.findBySemesterId(semesterId).stream()
                .anyMatch(d -> d.getStatus() == DeliberationStatus.VALIDATED
                            || d.getStatus() == DeliberationStatus.LOCKED);
        if (!done) {
            throw new BusinessException(
                    "Le classement n'est pas disponible : la délibération n'est pas encore validée pour ce semestre.",
                    HttpStatus.FORBIDDEN);
        }
    }

    private List<RankingEntry> buildRanking(List<Deliberation> sorted) {
        List<RankingEntry> ranking = new ArrayList<>();
        int rank = 1;
        BigDecimal prevAvg = null;
        int prevRank = 1;

        for (Deliberation d : sorted) {
            // Same average → same rank (dense ranking)
            if (prevAvg != null && d.getSemesterAverage().compareTo(prevAvg) == 0) {
                rank = prevRank;
            } else {
                prevRank = rank;
            }
            prevAvg = d.getSemesterAverage();

            ranking.add(RankingEntry.builder()
                    .rank(rank)
                    .studentId(d.getStudent().getId())
                    .studentName(d.getStudent().getFirstName() + " " + d.getStudent().getLastName())
                    .studentCne(d.getStudent().getCne())
                    .groupName(d.getStudent().getGroup() != null
                            ? d.getStudent().getGroup().getName() : "—")
                    .semesterAverage(d.getSemesterAverage())
                    .result(d.getResult())
                    .isCompensated(d.getIsCompensated())
                    .build());

            rank++;
        }
        return ranking;
    }
}
