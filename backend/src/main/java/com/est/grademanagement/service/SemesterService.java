package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.CreateSemesterRequest;
import com.est.grademanagement.dto.response.SemesterResponse;
import com.est.grademanagement.dto.response.SemesterSummaryResponse;
import com.est.grademanagement.entity.AcademicYear;
import com.est.grademanagement.entity.Deliberation;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.entity.Semester;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SemesterService {

    private final SemesterRepository semesterRepository;
    private final AcademicYearRepository academicYearRepository;
    private final ModuleRepository moduleRepository;
    private final GradeRepository gradeRepository;
    private final ClaimRepository claimRepository;
    private final DeliberationRepository deliberationRepository;
    private final DeliberationPVRepository deliberationPVRepository;
    private final GradePeriodRepository gradePeriodRepository;
    private final ClaimPeriodRepository claimPeriodRepository;
    private final TeacherModuleRepository teacherModuleRepository;
    private final ModulePrerequisiteRepository modulePrerequisiteRepository;
    private final ImportLogRepository importLogRepository;

    public List<SemesterResponse> getAll() {
        return semesterRepository.findAll().stream().map(this::toResponse).toList();
    }

    public SemesterSummaryResponse getSummary(Long id) {
        Semester semester = semesterRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Semester", id));

        List<Module> modules = moduleRepository.findBySemesterId(id);

        int gradeCount = modules.stream()
                .mapToInt(m -> gradeRepository.findByModuleId(m.getId()).size())
                .sum();
        int claimCount = claimRepository.findBySemesterId(id).size();
        int deliberationCount = deliberationRepository.findBySemesterId(id).size();

        return SemesterSummaryResponse.builder()
                .semesterId(semester.getId())
                .semesterName(semester.getName())
                .moduleCount(modules.size())
                .gradeCount(gradeCount)
                .deliberationCount(deliberationCount)
                .claimCount(claimCount)
                .build();
    }

    @Transactional
    public SemesterResponse create(CreateSemesterRequest request) {
        AcademicYear year = academicYearRepository.findById(request.getAcademicYearId())
                .orElseThrow(() -> new ResourceNotFoundException("AcademicYear", request.getAcademicYearId()));

        requireAvailableNumber(year, request.getNumber());
        validateDates(request.getStartDate(), request.getEndDate(), year);

        Semester semester = Semester.builder()
                .name(request.getName())
                .number(request.getNumber())
                .academicYear(year)
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .build();

        return toResponse(semesterRepository.save(semester));
    }

    @Transactional
    public SemesterResponse update(Long id, CreateSemesterRequest request) {
        Semester semester = semesterRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Semester", id));

        AcademicYear year = semester.getAcademicYear();
        if (!semester.getNumber().equals(request.getNumber())) {
            requireAvailableNumber(year, request.getNumber());
        }
        validateDates(request.getStartDate(), request.getEndDate(), year);

        semester.setName(request.getName());
        semester.setNumber(request.getNumber());
        semester.setStartDate(request.getStartDate());
        semester.setEndDate(request.getEndDate());
        return toResponse(semesterRepository.save(semester));
    }

    @Transactional
    public void delete(Long id) {
        Semester semester = semesterRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Semester", id));

        List<Module> modules = moduleRepository.findBySemesterId(id);
        for (Module module : modules) {
            Long moduleId = module.getId();
            claimRepository.deleteAll(claimRepository.findByModuleId(moduleId));
            gradeRepository.deleteAll(gradeRepository.findByModuleId(moduleId));
            importLogRepository.deleteAll(importLogRepository.findByModuleId(moduleId));
            teacherModuleRepository.deleteAll(teacherModuleRepository.findByModuleId(moduleId));
            modulePrerequisiteRepository.deleteAll(
                    modulePrerequisiteRepository.findByModuleId(moduleId));
            modulePrerequisiteRepository.deleteAll(
                    modulePrerequisiteRepository.findByRequiredModuleId(moduleId));
            moduleRepository.delete(module);
        }

        claimRepository.deleteAll(claimRepository.findBySemesterId(id));
        List<Deliberation> deliberations = deliberationRepository.findBySemesterId(id);
        deliberations.forEach(d -> deliberationPVRepository.findByDeliberationId(d.getId())
                .ifPresent(deliberationPVRepository::delete));
        deliberationRepository.deleteAll(deliberations);
        claimPeriodRepository.deleteAll(claimPeriodRepository.findBySemesterId(id));
        gradePeriodRepository.deleteAll(gradePeriodRepository.findBySemesterId(id));

        semesterRepository.delete(semester);
    }

    private void requireAvailableNumber(AcademicYear year, Integer number) {
        if (semesterRepository.existsByAcademicYearIdAndNumber(year.getId(), number)) {
            throw new BusinessException("Le semestre n° " + number + " existe déjà pour l’année "
                    + year.getLabel() + ".", HttpStatus.CONFLICT);
        }
    }

    private void validateDates(LocalDate startDate, LocalDate endDate, AcademicYear year) {
        if (startDate == null || endDate == null) return;

        if (startDate.isAfter(endDate)) {
            throw new BusinessException("La date de début doit être avant la date de fin");
        }
        if (startDate.isBefore(year.getStartDate()) || startDate.isAfter(year.getEndDate())) {
            throw new BusinessException(
                "La date de début doit être comprise dans l'année académique ("
                + year.getStartDate() + " → " + year.getEndDate() + ")"
            );
        }
        if (endDate.isBefore(year.getStartDate()) || endDate.isAfter(year.getEndDate())) {
            throw new BusinessException(
                "La date de fin doit être comprise dans l'année académique ("
                + year.getStartDate() + " → " + year.getEndDate() + ")"
            );
        }
    }

    private SemesterResponse toResponse(Semester s) {
        return SemesterResponse.builder()
                .id(s.getId())
                .name(s.getName())
                .number(s.getNumber())
                .academicYearId(s.getAcademicYear().getId())
                .academicYearLabel(s.getAcademicYear().getLabel())
                .startDate(s.getStartDate())
                .endDate(s.getEndDate())
                .createdAt(s.getCreatedAt())
                .build();
    }
}
