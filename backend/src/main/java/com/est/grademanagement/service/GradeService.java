package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.CreateGradeRequest;
import com.est.grademanagement.dto.request.RetakeGradeRequest;
import com.est.grademanagement.dto.request.UpdateGradeRequest;
import com.est.grademanagement.dto.response.GradeResponse;
import com.est.grademanagement.entity.Grade;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.entity.Student;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.AuditAction;
import com.est.grademanagement.enums.GradePeriodType;
import com.est.grademanagement.enums.GradeStatus;
import com.est.grademanagement.enums.NotificationType;
import com.est.grademanagement.enums.Role;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.GradePeriodClosedException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.enums.DeliberationStatus;
import com.est.grademanagement.repository.DeliberationRepository;
import com.est.grademanagement.repository.GradePeriodRepository;
import com.est.grademanagement.repository.GradeRepository;
import com.est.grademanagement.repository.ModuleRepository;
import com.est.grademanagement.repository.StudentRepository;
import com.est.grademanagement.repository.TeacherModuleRepository;
import com.est.grademanagement.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GradeService {

    private final GradeRepository gradeRepository;
    private final StudentRepository studentRepository;
    private final ModuleRepository moduleRepository;
    private final GradePeriodRepository gradePeriodRepository;
    private final DeliberationRepository deliberationRepository;
    private final GradeCalculationService calculationService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final UserRepository userRepository;
    private final TeacherModuleRepository teacherModuleRepository;
    private final SemesterWorkflowService workflow;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GradeResponse createOrUpdate(CreateGradeRequest request, String username) {
        Student student = studentRepository.findById(request.getStudentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student", request.getStudentId()));
        Module module = moduleRepository.findById(request.getModuleId())
                .orElseThrow(() -> new ResourceNotFoundException("Module", request.getModuleId()));

        checkGradePeriodOpen(module.getSemester().getId(), GradePeriodType.NORMAL);
        checkDeliberationNotLocked(student.getId(), module.getSemester().getId());

        calculationService.validateGradeRange(request.getCcGrade(), "CC");
        calculationService.validateGradeRange(request.getTpGrade(), "TP");
        calculationService.validateGradeRange(request.getEfGrade(), "EF");

        Grade grade = gradeRepository.findByStudentIdAndModuleId(student.getId(), module.getId())
                .orElse(Grade.builder().student(student).module(module).build());

        boolean isNew = grade.getId() == null;
        Map<String, Object> oldSnapshot = isNew ? null : Map.of(
                "cc", grade.getCcGrade() != null ? grade.getCcGrade() : "null",
                "tp", grade.getTpGrade() != null ? grade.getTpGrade() : "null",
                "ef", grade.getEfGrade() != null ? grade.getEfGrade() : "null",
                "nf", grade.getNfNormal() != null ? grade.getNfNormal() : "null"
        );

        grade.setCcGrade(request.getCcGrade());
        grade.setTpGrade(request.getTpGrade());
        grade.setEfGrade(request.getEfGrade());

        var nfNormal = calculationService.calculateNFNormal(
                request.getCcGrade(), request.getTpGrade(), request.getEfGrade(), module);
        grade.setNfNormal(nfNormal);
        grade.setNfFinal(nfNormal);
        grade.setStatus(calculationService.determineStatus(nfNormal));

        Grade saved = gradeRepository.save(grade);

        notificationService.send(student.getUser(), NotificationType.GRADE_ADDED,
                "Vos notes pour le module \"" + module.getName()
                + (isNew ? "\" ont été saisies. NF: " : "\" ont été mises à jour. NF: ")
                + nfNormal);

        String adminMsg = "L'enseignant " + username
                + (isNew ? " a saisi la note de " : " a modifié la note de ")
                + student.getFirstName() + " " + student.getLastName()
                + " pour le module \"" + module.getName() + "\". NF: " + nfNormal;
        userRepository.findByRole(Role.ROLE_ADMIN).forEach(admin ->
                notificationService.send(admin, NotificationType.GRADE_CORRECTED, adminMsg));
        if (module.getDepartment() != null && module.getDepartment().getHeadTeacher() != null) {
            User headUser = module.getDepartment().getHeadTeacher().getUser();
            if (!headUser.getUsername().equals(username)) {
                String headMsg = "L'enseignant " + username
                        + (isNew ? " a saisi la note de " : " a modifié la note de ")
                        + student.getFirstName() + " " + student.getLastName()
                        + " pour le module \"" + module.getName() + "\" (filière "
                        + module.getDepartment().getName() + "). NF: " + nfNormal;
                notificationService.send(headUser, NotificationType.GRADE_CORRECTED, headMsg);
            }
        }

        User performer = userRepository.findByUsername(username).orElse(null);
        auditLogService.log("Grade", saved.getId(), isNew ? AuditAction.CREATE : AuditAction.UPDATE,
                oldSnapshot,
                Map.of("cc", request.getCcGrade() != null ? request.getCcGrade() : "null",
                       "tp", request.getTpGrade() != null ? request.getTpGrade() : "null",
                       "ef", request.getEfGrade() != null ? request.getEfGrade() : "null",
                       "nf", nfNormal != null ? nfNormal : "null"),
                performer, null);

        return toResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GradeResponse submitRetake(Long gradeId, RetakeGradeRequest request, String username) {
        Long semesterId = gradeRepository.findSemesterIdByGradeId(gradeId)
                .orElseThrow(() -> new ResourceNotFoundException("Grade", gradeId));
        checkGradePeriodOpen(semesterId, GradePeriodType.RETAKE);
        Grade grade = gradeRepository.findById(gradeId)
                .orElseThrow(() -> new ResourceNotFoundException("Grade", gradeId));

        var group = grade.getStudent().getGroup();
        User performer = requireRetakeAssignment(username, grade.getModule().getId(),
                group == null ? null : group.getId());
        if (!calculationService.isRetakePending(grade)) {
            throw new BusinessException("Cet étudiant n’a pas de note de rattrapage à saisir pour ce module.");
        }
        checkDeliberationNotLocked(grade.getStudent().getId(), semesterId);
        calculationService.validateGradeRange(request.getRetakeGrade(), "Note de rattrapage");
        return saveRetake(grade, request.getRetakeGrade(), performer);
    }

    User requireRetakeAssignment(String username, Long moduleId, Long groupId) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new AccessDeniedException("Compte introuvable."));
        if (groupId == null
                || (user.getRole() != Role.ROLE_TEACHER && user.getRole() != Role.ROLE_HEAD_OF_DEPARTMENT)
                || !teacherModuleRepository.existsByTeacherUserIdAndModuleIdAndGroupId(
                        user.getId(), moduleId, groupId)) {
            throw new AccessDeniedException("Ce module n’est pas affecté à votre compte pour ce groupe.");
        }
        return user;
    }

    GradeResponse saveRetake(Grade grade, BigDecimal retakeGrade, User performer) {
        BigDecimal oldNfFinal = grade.getNfFinal();
        grade.setRetakeGrade(retakeGrade);
        BigDecimal newNfFinal = calculationService.calculateNFFinal(grade.getNfNormal(), retakeGrade);
        grade.setNfFinal(newNfFinal);
        grade.setIsRetakeDone(true);
        grade.setStatus(newNfFinal.compareTo(BigDecimal.TEN) >= 0 ? GradeStatus.VALIDATED : GradeStatus.FAILED);

        Grade saved = gradeRepository.save(grade);

        notificationService.send(grade.getStudent().getUser(), NotificationType.GRADE_ADDED,
                "Votre note de rattrapage pour " + grade.getModule().getName()
                        + " a été enregistrée. NF final: " + saved.getNfFinal());

        auditLogService.log("Grade", saved.getId(), AuditAction.UPDATE,
                Map.of("nfFinal", oldNfFinal != null ? oldNfFinal : "null"),
                Map.of("retakeGrade", retakeGrade, "nfFinal", saved.getNfFinal()),
                performer, null);

        return toResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GradeResponse update(Long gradeId, UpdateGradeRequest request, String username) {
        Grade grade = gradeRepository.findById(gradeId)
                .orElseThrow(() -> new ResourceNotFoundException("Grade", gradeId));

        checkGradePeriodOpen(grade.getModule().getSemester().getId(), GradePeriodType.NORMAL);
        checkDeliberationNotLocked(grade.getStudent().getId(), grade.getModule().getSemester().getId());

        calculationService.validateGradeRange(request.getCcGrade(), "CC");
        calculationService.validateGradeRange(request.getTpGrade(), "TP");
        calculationService.validateGradeRange(request.getEfGrade(), "EF");

        Map<String, Object> oldSnapshot = Map.of(
                "cc", grade.getCcGrade() != null ? grade.getCcGrade() : "null",
                "tp", grade.getTpGrade() != null ? grade.getTpGrade() : "null",
                "ef", grade.getEfGrade() != null ? grade.getEfGrade() : "null",
                "nf", grade.getNfNormal() != null ? grade.getNfNormal() : "null"
        );

        grade.setCcGrade(request.getCcGrade());
        grade.setTpGrade(request.getTpGrade());
        grade.setEfGrade(request.getEfGrade());

        var nfNormal = calculationService.calculateNFNormal(
                request.getCcGrade(), request.getTpGrade(), request.getEfGrade(), grade.getModule());
        grade.setNfNormal(nfNormal);
        grade.setNfFinal(nfNormal);
        grade.setStatus(calculationService.determineStatus(nfNormal));

        Grade saved = gradeRepository.save(grade);

        notificationService.send(grade.getStudent().getUser(), NotificationType.GRADE_ADDED,
                "Vos notes pour le module " + grade.getModule().getName()
                        + " ont été mises à jour. NF: " + nfNormal);

        String adminMsg = "L'enseignant " + username + " a modifié la note de "
                + grade.getStudent().getFirstName() + " " + grade.getStudent().getLastName()
                + " pour le module \"" + grade.getModule().getName() + "\". NF: " + nfNormal;
        userRepository.findByRole(Role.ROLE_ADMIN).forEach(admin ->
                notificationService.send(admin, NotificationType.GRADE_CORRECTED, adminMsg));
        if (grade.getModule().getDepartment() != null && grade.getModule().getDepartment().getHeadTeacher() != null) {
            User headUser = grade.getModule().getDepartment().getHeadTeacher().getUser();
            if (!headUser.getUsername().equals(username)) {
                String headMsg = "L'enseignant " + username + " a modifié la note de "
                        + grade.getStudent().getFirstName() + " " + grade.getStudent().getLastName()
                        + " pour le module \"" + grade.getModule().getName() + "\" (filière "
                        + grade.getModule().getDepartment().getName() + "). NF: " + nfNormal;
                notificationService.send(headUser, NotificationType.GRADE_CORRECTED, headMsg);
            }
        }

        User performer = userRepository.findByUsername(username).orElse(null);
        auditLogService.log("Grade", saved.getId(), AuditAction.UPDATE,
                oldSnapshot,
                Map.of("cc", request.getCcGrade() != null ? request.getCcGrade() : "null",
                       "tp", request.getTpGrade() != null ? request.getTpGrade() : "null",
                       "ef", request.getEfGrade() != null ? request.getEfGrade() : "null",
                       "nf", nfNormal != null ? nfNormal : "null"),
                performer, null);

        return toResponse(saved);
    }

    public List<GradeResponse> getByStudent(Long studentId) {
        return gradeRepository.findByStudentId(studentId).stream().map(this::toResponse).toList();
    }

    public List<GradeResponse> getByGroup(Long groupId) {
        return gradeRepository.findByGroupId(groupId).stream().map(this::toResponse).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public int deleteByGroupAndModule(Long groupId, Long moduleId, String username) {
        List<Grade> grades = gradeRepository.findByModuleIdAndGroupId(moduleId, groupId);
        if (grades.isEmpty()) return 0;
        workflow.requireBeforeDeliberation(workflow.lockSemester(grades.getFirst().getModule().getSemester().getId()));
        User performer = userRepository.findByUsername(username).orElse(null);
        grades.forEach(g -> auditLogService.log("Grade", g.getId(), AuditAction.DELETE,
                Map.of("cc", g.getCcGrade() != null ? g.getCcGrade() : "null",
                       "tp", g.getTpGrade() != null ? g.getTpGrade() : "null",
                       "ef", g.getEfGrade() != null ? g.getEfGrade() : "null",
                       "nf", g.getNfFinal() != null ? g.getNfFinal() : "null"),
                null, performer, null));
        return gradeRepository.deleteByModuleIdAndGroupId(moduleId, groupId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long gradeId, String username) {
        Grade grade = gradeRepository.findById(gradeId)
                .orElseThrow(() -> new ResourceNotFoundException("Grade", gradeId));
        workflow.requireBeforeDeliberation(workflow.lockSemester(grade.getModule().getSemester().getId()));
        User performer = userRepository.findByUsername(username).orElse(null);
        auditLogService.log("Grade", gradeId, AuditAction.DELETE,
                Map.of("cc", grade.getCcGrade() != null ? grade.getCcGrade() : "null",
                       "tp", grade.getTpGrade() != null ? grade.getTpGrade() : "null",
                       "ef", grade.getEfGrade() != null ? grade.getEfGrade() : "null",
                       "nf", grade.getNfFinal() != null ? grade.getNfFinal() : "null"),
                null, performer, null);
        gradeRepository.deleteById(gradeId);
    }

    public GradeResponse getById(Long gradeId) {
        return toResponse(gradeRepository.findById(gradeId)
                .orElseThrow(() -> new ResourceNotFoundException("Grade", gradeId)));
    }

    private void checkDeliberationNotLocked(Long studentId, Long semesterId) {
        deliberationRepository.findByStudentIdAndSemesterId(studentId, semesterId)
                .ifPresent(d -> {
                    if (d.getStatus() == DeliberationStatus.LOCKED) {
                        throw new BusinessException(
                                "Grade modification is blocked: deliberation is locked for this semester");
                    }
                });
    }

    void checkGradePeriodOpen(Long semesterId, GradePeriodType type) {
        workflow.requireBeforeDeliberation(workflow.lockSemester(semesterId));
        var period = gradePeriodRepository.findOpenPeriod(semesterId, type, LocalDateTime.now());
        if (period.isEmpty()) {
            throw new GradePeriodClosedException(
                    "La période de saisie [" + type + "] est fermée pour ce semestre");
        }
    }

    private GradeResponse toResponse(Grade g) {
        // Always derive nfFinal from stored components so stale DB values never reach the UI
        BigDecimal nfFinal = Boolean.TRUE.equals(g.getIsRetakeDone()) && g.getRetakeGrade() != null
                ? calculationService.calculateNFFinal(g.getNfNormal(), g.getRetakeGrade())
                : g.getNfNormal();

        // Recalculate status for retake-done grades (fixes stale RETAKE status after nfFinal >= 10)
        GradeStatus status;
        if (Boolean.TRUE.equals(g.getIsRetakeDone())) {
            status = nfFinal != null && nfFinal.compareTo(BigDecimal.TEN) >= 0
                    ? GradeStatus.VALIDATED : GradeStatus.FAILED;
        } else {
            status = g.getStatus();
        }

        return GradeResponse.builder()
                .id(g.getId())
                .studentId(g.getStudent().getId())
                .studentName(g.getStudent().getFirstName() + " " + g.getStudent().getLastName())
                .studentCne(g.getStudent().getCne())
                .moduleId(g.getModule().getId())
                .moduleName(g.getModule().getName())
                .moduleCode(g.getModule().getCode())
                .ccGrade(g.getCcGrade())
                .tpGrade(g.getTpGrade())
                .efGrade(g.getEfGrade())
                .nfNormal(g.getNfNormal())
                .retakeGrade(g.getRetakeGrade())
                .nfFinal(nfFinal)
                .status(status)
                .isRetakeDone(g.getIsRetakeDone())
                .hasTp(g.getModule().getHasTp())
                .createdAt(g.getCreatedAt())
                .updatedAt(g.getUpdatedAt())
                .build();
    }
}
