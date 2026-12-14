package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.CreateAcademicYearRequest;
import com.est.grademanagement.dto.response.AcademicYearResponse;
import com.est.grademanagement.dto.response.AcademicYearSummaryResponse;
import com.est.grademanagement.entity.*;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.enums.AcademicYearStatus;
import com.est.grademanagement.enums.NotificationType;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AcademicYearService {

    private final AcademicYearRepository academicYearRepository;
    private final StudentGroupRepository groupRepository;
    private final StudentRepository studentRepository;
    private final SemesterRepository semesterRepository;
    private final DepartmentRepository departmentRepository;
    private final ModuleRepository moduleRepository;
    private final GradeRepository gradeRepository;
    private final ClaimRepository claimRepository;
    private final DeliberationRepository deliberationRepository;
    private final DeliberationPVRepository deliberationPVRepository;
    private final AbsenceRepository absenceRepository;
    private final GradePeriodRepository gradePeriodRepository;
    private final ClaimPeriodRepository claimPeriodRepository;
    private final TeacherModuleRepository teacherModuleRepository;
    private final ModulePrerequisiteRepository modulePrerequisiteRepository;
    private final ImportLogRepository importLogRepository;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final NotificationService notificationService;

    public List<AcademicYearResponse> getAll() {
        return academicYearRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public AcademicYearSummaryResponse getSummary(Long id) {
        AcademicYear year = academicYearRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AcademicYear", id));

        List<StudentGroup> groups = groupRepository.findByAcademicYearId(id);
        List<Semester> semesters = semesterRepository.findByAcademicYearId(id);

        Set<Long> studentIds = new HashSet<>();
        groups.forEach(g -> studentRepository.findByGroupId(g.getId())
                .forEach(s -> studentIds.add(s.getId())));
        studentRepository.findByAcademicYearId(id).forEach(s -> studentIds.add(s.getId()));

        int moduleCount = semesters.stream()
                .mapToInt(s -> moduleRepository.findBySemesterId(s.getId()).size())
                .sum();
        int gradeCount = semesters.stream()
                .flatMap(s -> moduleRepository.findBySemesterId(s.getId()).stream())
                .mapToInt(m -> gradeRepository.findByModuleId(m.getId()).size())
                .sum();
        int deliberationCount = semesters.stream()
                .mapToInt(s -> deliberationRepository.findBySemesterId(s.getId()).size())
                .sum();
        int claimCount = semesters.stream()
                .mapToInt(s -> claimRepository.findBySemesterId(s.getId()).size())
                .sum();

        return AcademicYearSummaryResponse.builder()
                .academicYearId(year.getId())
                .academicYearLabel(year.getLabel())
                .status(year.getStatus().name())
                .groupCount(groups.size())
                .studentCount(studentIds.size())
                .semesterCount(semesters.size())
                .moduleCount(moduleCount)
                .gradeCount(gradeCount)
                .deliberationCount(deliberationCount)
                .claimCount(claimCount)
                .build();
    }

    @Transactional
    public AcademicYearResponse create(CreateAcademicYearRequest request) {
        if (request.getStartDate().isAfter(request.getEndDate())) {
            throw new BusinessException("La date de début doit être avant la date de fin");
        }
        AcademicYear year = AcademicYear.builder()
                .label(request.getLabel())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .isCurrent(false)
                .status(AcademicYearStatus.UPCOMING)
                .build();
        return toResponse(academicYearRepository.save(year));
    }

    @Transactional
    public AcademicYearResponse update(Long id, CreateAcademicYearRequest request) {
        AcademicYear year = academicYearRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AcademicYear", id));
        if (request.getStartDate().isAfter(request.getEndDate())) {
            throw new BusinessException("La date de début doit être avant la date de fin");
        }

        List<String> outOfRange = semesterRepository.findByAcademicYearId(id).stream()
                .filter(s -> s.getStartDate() != null && s.getEndDate() != null)
                .filter(s -> s.getStartDate().isBefore(request.getStartDate())
                          || s.getEndDate().isAfter(request.getEndDate()))
                .map(Semester::getName)
                .toList();
        if (!outOfRange.isEmpty()) {
            throw new BusinessException(
                "Les semestres suivants dépassent le nouvel intervalle : "
                + String.join(", ", outOfRange)
                + ". Modifiez d'abord leurs dates.");
        }

        year.setLabel(request.getLabel());
        year.setStartDate(request.getStartDate());
        year.setEndDate(request.getEndDate());
        return toResponse(academicYearRepository.save(year));
    }

    @Transactional
    public AcademicYearResponse activate(Long id) {
        AcademicYear year = academicYearRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AcademicYear", id));

        // Validation
        List<Semester> semesters = semesterRepository.findByAcademicYearId(id);
        if (semesters.isEmpty()) {
            throw new BusinessException("Impossible d'activer une année sans semestres. Ajoutez au moins un semestre.");
        }
        List<StudentGroup> groups = groupRepository.findByAcademicYearId(id);
        if (groups.isEmpty()) {
            throw new BusinessException("Impossible d'activer une année sans groupes. Ajoutez au moins un groupe.");
        }

        // Archiver l'ancienne année active
        academicYearRepository.findAll().forEach(y -> {
            if (!y.getId().equals(id) && Boolean.TRUE.equals(y.getIsCurrent())) {
                y.setIsCurrent(false);
                y.setStatus(AcademicYearStatus.ARCHIVED);
                academicYearRepository.save(y);
            }
        });

        year.setIsCurrent(true);
        year.setStatus(AcademicYearStatus.ACTIVE);
        AcademicYearResponse response = toResponse(academicYearRepository.save(year));

        // Notifications
        String msg = "L'année académique \"" + year.getLabel() + "\" est maintenant active.";

        // Étudiants (dédupliqués)
        Set<Long> seenStudentIds = new HashSet<>();
        Stream.concat(
            studentRepository.findByAcademicYearId(id).stream(),
            groups.stream().flatMap(g -> studentRepository.findByGroupId(g.getId()).stream())
        ).filter(s -> seenStudentIds.add(s.getId()))
         .forEach(s -> notificationService.send(s.getUser(), NotificationType.ACADEMIC_YEAR_ACTIVATED, msg));

        // Enseignants affectés aux modules des semestres
        List<Long> moduleIds = semesters.stream()
                .flatMap(s -> moduleRepository.findBySemesterId(s.getId()).stream())
                .map(m -> m.getId())
                .toList();
        if (!moduleIds.isEmpty()) {
            teacherModuleRepository.findDistinctUsersByModuleIds(moduleIds)
                    .forEach(u -> notificationService.send(u, NotificationType.ACADEMIC_YEAR_ACTIVATED, msg));
        }

        return response;
    }

    @Transactional
    public void delete(Long id) {
        if (!academicYearRepository.existsById(id)) {
            throw new ResourceNotFoundException("AcademicYear", id);
        }

        // Collect student user IDs before deletion (needed for notifications + user deletion)
        Set<Long> studentUserIds = new HashSet<>();
        studentUserIds.addAll(studentRepository.findUserIdsByAcademicYearId(id));
        studentUserIds.addAll(studentRepository.findUserIdsByGroupAcademicYearId(id));

        // Nullify audit log references to student users (ON DELETE SET NULL equivalent via JPQL)
        if (!studentUserIds.isEmpty()) {
            auditLogRepository.nullifyPerformedByIds(studentUserIds);
        }

        // Delete all data in FK-safe order using immediate bulk JPQL deletes

        // 1. Claims (reference grades, students, modules, semesters)
        claimRepository.deleteAllByAcademicYearId(id);

        // 2. Grades (reference students, modules)
        gradeRepository.deleteAllByAcademicYearId(id);

        // 3. Deliberation PVs (reference deliberations)
        deliberationPVRepository.deleteAllByAcademicYearId(id);

        // 4. Deliberations (reference students, semesters)
        deliberationRepository.deleteAllByAcademicYearId(id);

        // 5. Absences (reference students, modules)
        absenceRepository.deleteAllByAcademicYearId(id);

        // 6. Notifications for student users
        if (!studentUserIds.isEmpty()) {
            notificationRepository.deleteByUserIdIn(studentUserIds);
        }

        // 7. Import logs (reference groups and modules)
        importLogRepository.deleteAllByGroupAcademicYearId(id);
        importLogRepository.deleteAllByModuleAcademicYearId(id);

        // 8. Teacher-module assignments (reference modules and groups)
        teacherModuleRepository.deleteAllByAcademicYearId(id);

        // 9. Module prerequisites (both directions)
        modulePrerequisiteRepository.deleteAllByAcademicYearId(id);

        // 10. Grade periods and claim periods (reference semesters)
        gradePeriodRepository.deleteAllByAcademicYearId(id);
        claimPeriodRepository.deleteAllByAcademicYearId(id);

        // 11. Modules (reference semesters and departments)
        moduleRepository.deleteAllByAcademicYearId(id);

        // 12. Semesters (reference departments and academic year)
        semesterRepository.deleteAllByAcademicYearId(id);

        // 13. Students (reference users, groups, academic year)
        studentRepository.deleteAllByGroupAcademicYearId(id);
        studentRepository.deleteAllByAcademicYearId(id);

        // 14. Groups (reference departments and academic year)
        groupRepository.deleteAllByAcademicYearId(id);

        // 15. Student users
        if (!studentUserIds.isEmpty()) {
            userRepository.deleteByIdIn(studentUserIds);
        }

        // 16. Departments (reference academic year)
        departmentRepository.deleteAllByAcademicYearId(id);

        // 17. Academic year
        academicYearRepository.deleteById(id);
    }

    private AcademicYearResponse toResponse(AcademicYear y) {
        return AcademicYearResponse.builder()
                .id(y.getId())
                .label(y.getLabel())
                .startDate(y.getStartDate())
                .endDate(y.getEndDate())
                .isCurrent(y.getIsCurrent())
                .status(y.getStatus())
                .createdAt(y.getCreatedAt())
                .build();
    }
}
