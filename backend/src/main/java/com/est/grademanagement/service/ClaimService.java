package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.ClaimRequest;
import com.est.grademanagement.dto.request.ExtendClaimPeriodRequest;
import com.est.grademanagement.dto.request.HeadDecisionRequest;
import com.est.grademanagement.dto.request.TeacherReviewRequest;
import com.est.grademanagement.dto.response.ClaimResponse;
import com.est.grademanagement.dto.response.ClaimStatsResponse;
import com.est.grademanagement.entity.*;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.enums.*;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class ClaimService {

    private static final int MAX_CLAIMS_PER_MODULE = 3;

    private final ClaimRepository claimRepository;
    private final ClaimPeriodRepository claimPeriodRepository;
    private final SemesterWorkflowService workflow;
    private final GradePeriodRepository gradePeriodRepository;
    private final GradeRepository gradeRepository;
    private final DeliberationRepository deliberationRepository;
    private final SemesterRepository semesterRepository;
    private final ModuleRepository moduleRepository;
    private final DepartmentRepository departmentRepository;
    private final TeacherRepository teacherRepository;
    private final TeacherModuleRepository teacherModuleRepository;
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final GradeCalculationService calculationService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    // ─────────────────────────────────────────────
    // SUBMIT (Student)
    // ─────────────────────────────────────────────

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ClaimResponse submitClaim(String studentUsername, ClaimRequest request) {
        User user = userRepository.findByUsername(studentUsername)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Student student = studentRepository.findByUserId(user.getId())
                .orElseThrow(() -> new BusinessException("No student profile for user: " + studentUsername));

        Grade grade = gradeRepository.findById(request.getGradeId())
                .orElseThrow(() -> new ResourceNotFoundException("Grade", request.getGradeId()));

        if (!grade.getStudent().getId().equals(student.getId())) {
            throw new BusinessException("This grade does not belong to you");
        }

        Long semesterId = grade.getModule().getSemester().getId();
        workflow.requireBeforeDeliberation(workflow.lockSemester(semesterId));

        // Check deliberation is not LOCKED
        deliberationRepository.findByStudentIdAndSemesterId(student.getId(), semesterId)
                .ifPresent(d -> {
                    if (d.getStatus() == DeliberationStatus.LOCKED) {
                        throw new BusinessException("Cannot submit claim: deliberation is locked");
                    }
                });

        // Verify active claim period exists for the requested session (NORMAL or RETAKE)
        String sessionLabel = request.getPeriodType() == GradePeriodType.RETAKE ? "rattrapage" : "normale";
        ClaimPeriod period = claimPeriodRepository
                .findBySemesterIdAndTypeAndIsActiveTrue(semesterId, request.getPeriodType())
                .orElseThrow(() -> new BusinessException(
                        "La période de réclamation (" + sessionLabel + ") est terminée pour ce semestre. Aucune nouvelle réclamation ne peut être soumise."));

        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(period.getOpenDate()) || now.isAfter(period.getCloseDate())) {
            throw new BusinessException("Claim period is not currently open");
        }

        List<ClaimType> submittedTypes = claimRepository.findTypesByStudentAndModule(
                student.getId(), grade.getModule().getId());
        if (submittedTypes.contains(request.getType())) {
            throw new BusinessException("Vous avez déjà soumis une réclamation de ce type pour ce module.");
        }
        if (submittedTypes.size() >= MAX_CLAIMS_PER_MODULE) {
            throw new BusinessException("Vous avez atteint la limite de trois réclamations pour ce module.");
        }

        Claim claim = Claim.builder()
                .student(student)
                .grade(grade)
                .module(grade.getModule())
                .semester(grade.getModule().getSemester())
                .type(request.getType())
                .description(request.getDescription())
                .requestedGrade(request.getRequestedGrade())
                .status(ClaimStatus.PENDING)
                .claimPeriod(period)
                .build();

        Claim saved = claimRepository.save(claim);

        // Notify student of receipt
        notificationService.send(user, NotificationType.CLAIM_SUBMITTED,
                "Votre réclamation pour " + grade.getModule().getName() + " a été soumise avec succès.");

        // Notify chef de filière (head of the module's department)
        Module module = grade.getModule();
        if (module.getDepartment() != null && module.getDepartment().getHeadTeacher() != null
                && module.getDepartment().getHeadTeacher().getUser() != null) {
            Teacher chefTeacher = module.getDepartment().getHeadTeacher();
            String etudiant = student.getFirstName() + " " + student.getLastName() + " (" + student.getCne() + ")";
            boolean chefEnseigneModule = !teacherModuleRepository
                    .findByTeacherIdAndModuleId(chefTeacher.getId(), module.getId()).isEmpty();
            if (!chefEnseigneModule) {
                // Cas 1 : module dans la filière mais non enseigné par le chef → notif superviseur uniquement
                notificationService.send(chefTeacher.getUser(),
                        NotificationType.CLAIM_SUBMITTED,
                        "Réclamation dans votre filière — L'étudiant " + etudiant
                        + " a soumis une réclamation sur le module " + module.getName()
                        + " (" + module.getDepartment().getName() + ") — Type : " + saved.getType()
                        + ". Ce module n'est pas rattaché à votre enseignement ; vous pouvez le transmettre à l'enseignant responsable.");
            } else {
                // Cas 2 : le chef enseigne ce module → décision directe, pas de transmit
                notificationService.send(chefTeacher.getUser(),
                        NotificationType.CLAIM_SUBMITTED,
                        "Réclamation dans votre filière — L'étudiant " + etudiant
                        + " a soumis une réclamation sur le module " + module.getName()
                        + " (" + module.getDepartment().getName() + ") — Type : " + saved.getType()
                        + ". Vous êtes l'enseignant de ce module, vous pouvez prendre la décision directement.");
                notificationService.send(chefTeacher.getUser(),
                        NotificationType.CLAIM_SUBMITTED,
                        "Réclamation sur votre module — L'étudiant " + etudiant
                        + " a soumis une réclamation sur le module " + module.getName()
                        + " — Type : " + saved.getType()
                        + ". En tant qu'enseignant de ce module, vous pouvez examiner et prendre la décision sans étape de transmission.");
                // Auto-transmit : la réclamation passe directement en UNDER_REVIEW
                saved.setHead(chefTeacher);
                saved.setStatus(ClaimStatus.UNDER_REVIEW);
                claimRepository.save(saved);
            }
        }

        return toResponse(saved);
    }

    // ─────────────────────────────────────────────
    // CHEF TRANSMIT → TEACHER
    // ─────────────────────────────────────────────

    @Transactional
    public ClaimResponse transmitClaim(Long claimId, String headUsername) {
        Claim claim = findById(claimId);
        validateStatus(claim, ClaimStatus.PENDING);

        Teacher head = teacherRepository.findByUserUsername(headUsername)
                .orElseThrow(() -> new BusinessException("No teacher/head profile found"));

        claim.setHead(head);
        claim.setStatus(ClaimStatus.UNDER_REVIEW);
        Claim saved = claimRepository.save(claim);

        Long groupId = claim.getStudent().getGroup() != null ? claim.getStudent().getGroup().getId() : null;
        String notifMsg = "Réclamation transmise — " + claim.getStudent().getFirstName()
                + " " + claim.getStudent().getLastName() + " (" + claim.getStudent().getCne() + ")"
                + " — Module : " + claim.getModule().getName()
                + " — Type : " + claim.getType() + ". Veuillez examiner et répondre.";

        teacherModuleRepository.findByModuleId(claim.getModule().getId()).stream()
                .filter(tm -> groupId == null || tm.getGroup().getId().equals(groupId))
                .map(tm -> tm.getTeacher().getUser())
                .distinct()
                .forEach(u -> notificationService.send(u, NotificationType.CLAIM_SUBMITTED, notifMsg));

        return toResponse(saved);
    }

    // ─────────────────────────────────────────────
    // TEACHER REVIEW
    // ─────────────────────────────────────────────

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ClaimResponse teacherReview(Long claimId, String teacherUsername, TeacherReviewRequest request) {
        Claim claim = findById(claimId);
        workflow.requireBeforeDeliberation(workflow.lockSemester(claim.getSemester().getId()));
        validateStatus(claim, ClaimStatus.UNDER_REVIEW); // Only after chef transmits

        teacherRepository.findByUserUsername(teacherUsername)
                .orElseThrow(() -> new BusinessException("No teacher profile found"));

        String decision = request.getDecision().toUpperCase();
        if (!decision.equals("ACCEPTED") && !decision.equals("REJECTED")) {
            throw new BusinessException("Decision must be ACCEPTED or REJECTED");
        }

        claim.setTeacherComment(request.getComment());
        claim.setTeacherDecision(decision);
        claim.setTeacherReviewedAt(LocalDateTime.now());

        if (decision.equals("ACCEPTED")) {
            claim.setStatus(ClaimStatus.ACCEPTED);
            if (request.getCorrectedGrade() != null) {
                claim.setNewGrade(request.getCorrectedGrade());
            }
        } else {
            claim.setStatus(ClaimStatus.REJECTED);
        }

        Claim saved = claimRepository.save(claim);

        // Apply grade correction immediately (no secondary chief approval step)
        if (decision.equals("ACCEPTED")) {
            applyCorrection(saved);
        }

        notificationService.send(claim.getStudent().getUser(), NotificationType.CLAIM_DECISION,
                "Votre réclamation (" + claim.getModule().getName() + ") a été "
                + (decision.equals("ACCEPTED") ? "approuvée" : "rejetée") + " par l'enseignant"
                + (request.getComment() != null && !request.getComment().isBlank()
                        ? " : " + request.getComment() : "."));

        return toResponse(saved);
    }

    // ─────────────────────────────────────────────
    // APPLY CORRECTION (auto-triggered on CONFIRMED)
    // ─────────────────────────────────────────────

    @Transactional
    public void applyCorrection(Claim claim) {
        Grade grade = claim.getGrade();
        BigDecimal newGrade = claim.getNewGrade() != null ? claim.getNewGrade() : claim.getRequestedGrade();

        if (newGrade == null) {
            log.warn("No correction grade for claim {} — closing without modification", claim.getId());
            claim.setCorrectionAppliedAt(LocalDateTime.now());
            claim.setStatus(ClaimStatus.CLOSED);
            return;
        }

        // Snapshot old value
        BigDecimal oldValue = switch (claim.getType()) {
            case CC      -> grade.getCcGrade();
            case TP      -> grade.getTpGrade();
            case EF      -> grade.getEfGrade();
            case NF_CALCUL -> grade.getNfNormal();
        };
        claim.setOldGrade(oldValue);
        claim.setNewGrade(newGrade);

        // Apply the correction
        switch (claim.getType()) {
            case CC      -> grade.setCcGrade(newGrade);
            case TP      -> grade.setTpGrade(newGrade);
            case EF      -> grade.setEfGrade(newGrade);
            case NF_CALCUL -> { /* recalculate below */ }
        }

        // Recalculate NF
        calculationService.recalculateAfterClaimCorrection(grade);
        gradeRepository.save(grade);

        // Recalculate semester average if deliberation exists
        deliberationRepository.findByStudentIdAndSemesterId(
                grade.getStudent().getId(),
                grade.getModule().getSemester().getId()
        ).ifPresent(deliberation -> {
            recalculateDeliberationAverage(deliberation);
            deliberationRepository.save(deliberation);
        });

        // Finalize claim
        claim.setCorrectionAppliedAt(LocalDateTime.now());
        claim.setStatus(ClaimStatus.CLOSED);

        // Audit log
        auditLogService.log("Grade", grade.getId(), AuditAction.UPDATE,
                Map.of("field", claim.getType(), "oldValue", oldValue != null ? oldValue : "null"),
                Map.of("field", claim.getType(), "newValue", newGrade, "nfFinal", grade.getNfFinal()),
                claim.getStudent().getUser(), null);

        notificationService.send(claim.getStudent().getUser(), NotificationType.GRADE_CORRECTED,
                "Votre note de " + claim.getModule().getName()
                        + " a été corrigée. Ancienne note: " + oldValue
                        + " → Nouvelle note: " + newGrade
                        + " | NF Final: " + grade.getNfFinal());
    }

    private void recalculateDeliberationAverage(Deliberation deliberation) {
        Long studentId = deliberation.getStudent().getId();
        Long semesterId = deliberation.getSemester().getId();

        List<Grade> grades = gradeRepository.findByStudentIdAndSemesterId(studentId, semesterId)
                .stream().filter(g -> g.getNfFinal() != null).toList();

        if (grades.isEmpty()) return;

        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal totalCoef = BigDecimal.ZERO;
        for (Grade g : grades) {
            BigDecimal coef = g.getModule().getCoefModule();
            weightedSum = weightedSum.add(g.getNfFinal().multiply(coef));
            totalCoef = totalCoef.add(coef);
        }

        if (totalCoef.compareTo(BigDecimal.ZERO) == 0) return;

        BigDecimal newAverage = weightedSum.divide(totalCoef, 2, RoundingMode.HALF_UP);
        deliberation.setSemesterAverage(newAverage);

        boolean hasFailedModule = grades.stream()
                .anyMatch(g -> g.getNfFinal().compareTo(new BigDecimal("4")) < 0);
        DeliberationResult result = hasFailedModule || newAverage.compareTo(new BigDecimal("10")) < 0
                ? DeliberationResult.FAILED
                : grades.stream().allMatch(g -> g.getNfFinal().compareTo(new BigDecimal("10")) >= 0)
                        ? DeliberationResult.VALIDATED : DeliberationResult.COMPENSATED;

        deliberation.setResult(result);
        // Mark as needing re-validation since data changed
        if (deliberation.getStatus() == DeliberationStatus.LOCKED) {
            deliberation.setStatus(DeliberationStatus.VALIDATED);
        }
    }

    // ─────────────────────────────────────────────
    // QUERIES
    // ─────────────────────────────────────────────

    public List<ClaimResponse> getClaimsForTeacher(String username) {
        Teacher teacher = teacherRepository.findByUserUsername(username)
                .orElseThrow(() -> new BusinessException("No teacher profile found"));
        List<Long> moduleIds = teacherModuleRepository.findByTeacherId(teacher.getId())
                .stream().map(tm -> tm.getModule().getId()).distinct().toList();
        if (moduleIds.isEmpty()) return List.of();
        return claimRepository.findByModuleIdInAndStatus(moduleIds, ClaimStatus.UNDER_REVIEW)
                .stream().map(this::toResponse).toList();
    }

    public List<ClaimResponse> getMyClams(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Student student = studentRepository.findByUserId(user.getId())
                .orElseThrow(() -> new BusinessException("No student profile"));
        return claimRepository.findByStudentId(student.getId()).stream()
                .map(this::toResponse).toList();
    }

    public ClaimResponse getById(Long claimId, String username) {
        Claim claim = findById(claimId);
        return toResponse(claim);
    }

    @Transactional
    public void cancelClaim(Long claimId, String username) {
        Claim claim = findById(claimId);
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!claim.getStudent().getUser().getUsername().equals(username)) {
            throw new BusinessException("You can only cancel your own claims");
        }
        if (claim.getStatus() != ClaimStatus.PENDING) {
            throw new BusinessException("Only PENDING claims can be cancelled");
        }
        claim.setStatus(ClaimStatus.CLOSED);
        claimRepository.save(claim);
    }

    @Transactional
    public void adminDeleteClaim(Long claimId) {
        if (!claimRepository.existsById(claimId)) {
            throw new ResourceNotFoundException("Claim not found: " + claimId);
        }
        claimRepository.deleteById(claimId);
    }

    @Transactional
    public void adminDeleteAllClaims() {
        claimRepository.deleteAll();
    }

    @Transactional(readOnly = true)
    public List<ClaimResponse> getAllClaims() {
        return claimRepository.findAll().stream()
                .filter(c -> c.getStudent() != null && c.getGrade() != null
                        && c.getModule() != null && c.getSemester() != null)
                .map(c -> {
                    try {
                        return toResponse(c);
                    } catch (Exception e) {
                        log.error("Failed to map claim {}: {}", c.getId(), e.getMessage());
                        return null;
                    }
                })
                .filter(r -> r != null)
                .toList();
    }

    @Transactional(readOnly = true)
    public java.util.Map<String, Long> getGlobalStats() {
        long total      = claimRepository.count();
        long pending    = claimRepository.countByStatus(ClaimStatus.PENDING);
        long underReview = claimRepository.countByStatus(ClaimStatus.UNDER_REVIEW);
        long resolved   = claimRepository.countByStatus(ClaimStatus.ACCEPTED)
                        + claimRepository.countByStatus(ClaimStatus.REJECTED)
                        + claimRepository.countByStatus(ClaimStatus.CONFIRMED)
                        + claimRepository.countByStatus(ClaimStatus.REJECTED_FINAL)
                        + claimRepository.countByStatus(ClaimStatus.CLOSED);
        return java.util.Map.of(
                "total", total,
                "pending", pending,
                "underReview", underReview,
                "resolved", resolved
        );
    }

    public List<ClaimResponse> getByModule(Long moduleId) {
        return claimRepository.findByModuleId(moduleId).stream().map(this::toResponse).toList();
    }

    public List<ClaimResponse> getByDepartment(Long departmentId) {
        return claimRepository.findAll().stream()
                .filter(c -> c.getModule().getDepartment().getId().equals(departmentId))
                .map(this::toResponse).toList();
    }

    public ClaimStatsResponse getStatsBySemester(Long semesterId) {
        List<Claim> claims = claimRepository.findBySemesterId(semesterId);
        String semesterName = semesterRepository.findById(semesterId)
                .map(s -> s.getName()).orElse("Unknown");

        Map<String, Long> byType = claims.stream()
                .collect(Collectors.groupingBy(c -> c.getType().name(), Collectors.counting()));
        Map<String, Long> byModule = claims.stream()
                .collect(Collectors.groupingBy(c -> c.getModule().getCode(), Collectors.counting()));

        return ClaimStatsResponse.builder()
                .semesterId(semesterId)
                .semesterName(semesterName)
                .totalClaims(claims.size())
                .pending(countByStatus(claims, ClaimStatus.PENDING))
                .underReview(countByStatus(claims, ClaimStatus.UNDER_REVIEW))
                .accepted(countByStatus(claims, ClaimStatus.ACCEPTED))
                .rejected(countByStatus(claims, ClaimStatus.REJECTED))
                .confirmed(countByStatus(claims, ClaimStatus.CONFIRMED))
                .rejectedFinal(countByStatus(claims, ClaimStatus.REJECTED_FINAL))
                .closed(countByStatus(claims, ClaimStatus.CLOSED))
                .byType(byType)
                .byModule(byModule)
                .build();
    }

    // ─────────────────────────────────────────────
    // CLAIM PERIODS
    // ─────────────────────────────────────────────

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public com.est.grademanagement.dto.response.ClaimPeriodResponse createClaimPeriod(
            com.est.grademanagement.dto.request.CreateClaimPeriodRequest request) {
        Semester semester = workflow.lockSemester(request.getSemesterId());
        workflow.requireBeforeDeliberation(semester);
        if (request.getOpenDate().isAfter(request.getCloseDate())) {
            throw new BusinessException("La date de fermeture doit être après la date d’ouverture.");
        }
        workflow.requireGradingClosed(semester.getId(), request.getType());
        if (request.getType() == GradePeriodType.RETAKE) {
            workflow.requireClaimsClosed(semester.getId(), GradePeriodType.NORMAL);
        } else if (gradePeriodRepository.findBySemesterIdAndType(semester.getId(), GradePeriodType.RETAKE).isPresent()) {
            throw new BusinessException("La saisie du rattrapage a déjà commencé.");
        }
        if (claimPeriodRepository.findBySemesterIdAndTypeAndIsActiveTrue(semester.getId(), request.getType()).isPresent()) {
            throw new BusinessException("Une période de réclamation est déjà active pour cette session.");
        }

        // ── Vérifier que tous les modules sont entièrement notés ──────────────
        List<Long> moduleIds = moduleRepository.findBySemesterId(semester.getId())
                .stream().map(Module::getId).toList();

        if (moduleIds.isEmpty()) {
            throw new BusinessException(
                    "Aucun module trouvé pour le semestre \"" + semester.getName() + "\".");
        }

        // Une seule requête retourne uniquement les paires incomplètes
        List<Object[]> incompletePairs = teacherModuleRepository.findIncompleteModuleGroupPairs(moduleIds);

        if (!incompletePairs.isEmpty()) {
            List<String> incomplete = new ArrayList<>();
            for (Object[] row : incompletePairs) {
                Long   moduleId = (Long)   row[0];
                Long   groupId  = (Long)   row[1];
                String modName  = (String) row[2];
                String grpName  = (String) row[3];
                String deptName = (String) row[5];
                long ungradedCount = studentRepository.countStudentsWithoutGradeForModule(groupId, moduleId);
                long studentCount  = studentRepository.countByGroupId(groupId);
                incomplete.add(deptName + "::" + modName + " – " + grpName
                        + " (" + (studentCount - ungradedCount) + "/" + studentCount + " notés)");
            }
            throw new BusinessException(
                    "Impossible de lancer la période de réclamation : notes manquantes pour | "
                    + String.join(" | ", incomplete));
        }
        // ─────────────────────────────────────────────────────────────────────

        ClaimPeriod period = ClaimPeriod.builder()
                .semester(semester)
                .type(request.getType())
                .openDate(request.getOpenDate())
                .closeDate(request.getCloseDate())
                .build();
        period.setIsActive(true);

        ClaimPeriod saved = claimPeriodRepository.save(period);

        String sessionLabel = request.getType() == GradePeriodType.RETAKE ? "rattrapage" : "normale";
        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy à HH:mm");
        String until = request.getCloseDate().format(fmt);

        String studentMsg = "La période de réclamation (" + sessionLabel + ") est ouverte pour le semestre \""
                + semester.getName() + "\". Soumettez vos réclamations avant le " + until + ".";
        String teacherMsg = "La période de réclamation (" + sessionLabel + ") est ouverte pour le semestre \""
                + semester.getName() + "\". Des réclamations peuvent être transmises sur vos modules jusqu'au " + until + ".";
        String chefMsg = "La période de réclamation (" + sessionLabel + ") est ouverte pour le semestre \""
                + semester.getName() + "\". Les étudiants peuvent soumettre des réclamations jusqu'au " + until + ".";

        if (request.getType() == GradePeriodType.RETAKE) {
            // ── RETAKE : uniquement les acteurs concernés par un status RETAKE ──
            List<Grade> retakeGrades = gradeRepository.findBySemesterIdAndStatus(semester.getId(), GradeStatus.RETAKE);

            // Étudiants avec status RETAKE
            List<User> retakeStudentUsers = retakeGrades.stream()
                    .map(g -> g.getStudent().getUser()).distinct().toList();
            notificationService.sendBatch(retakeStudentUsers, NotificationType.CLAIM_PERIOD_OPEN, studentMsg);

            // Enseignants ayant au moins un étudiant RETAKE dans leur module/groupe
            List<User> retakeTeacherUsers = retakeGrades.stream()
                    .flatMap(g -> teacherModuleRepository
                            .findByModuleIdAndGroupId(g.getModule().getId(), g.getStudent().getGroup().getId())
                            .stream().map(tm -> tm.getTeacher().getUser()))
                    .distinct().toList();
            notificationService.sendBatch(retakeTeacherUsers, NotificationType.CLAIM_PERIOD_OPEN, teacherMsg);

            // Chefs : département a des modules RETAKE (cond. 1) OU chef affecté à un module RETAKE (cond. 2)
            java.util.Set<User> retakeChefSet = new java.util.HashSet<>();
            retakeGrades.stream()
                    .map(g -> g.getModule().getDepartment())
                    .distinct()
                    .filter(d -> d.getHeadTeacher() != null && d.getHeadTeacher().getUser() != null)
                    .map(d -> d.getHeadTeacher().getUser())
                    .forEach(retakeChefSet::add);
            retakeTeacherUsers.stream()
                    .filter(u -> u.getRole() == Role.ROLE_HEAD_OF_DEPARTMENT)
                    .forEach(retakeChefSet::add);
            notificationService.sendBatch(new java.util.ArrayList<>(retakeChefSet), NotificationType.CLAIM_PERIOD_OPEN, chefMsg);
        } else {
            // ── NORMAL : tous les acteurs du semestre ────────────────────────
            List<User> studentUsers = studentRepository
                    .findAllStudentsByAcademicYearId(semester.getAcademicYear().getId())
                    .stream().map(s -> s.getUser()).toList();
            notificationService.sendBatch(studentUsers, NotificationType.CLAIM_PERIOD_OPEN, studentMsg);

            if (!moduleIds.isEmpty()) {
                List<User> teacherUsers = teacherModuleRepository.findDistinctUsersByModuleIds(moduleIds);
                notificationService.sendBatch(teacherUsers, NotificationType.CLAIM_PERIOD_OPEN, teacherMsg);

                List<Long> deptIds = teacherModuleRepository.findDistinctModuleGroupPairs(moduleIds)
                        .stream().map(r -> (Long) r[4]).distinct().toList();
                List<User> chefUsers = new java.util.ArrayList<>();
                departmentRepository.findAllById(deptIds).forEach(dept -> {
                    if (dept.getHeadTeacher() != null && dept.getHeadTeacher().getUser() != null) {
                        chefUsers.add(dept.getHeadTeacher().getUser());
                    }
                });
                notificationService.sendBatch(chefUsers, NotificationType.CLAIM_PERIOD_OPEN, chefMsg);
            }
        }

        return toPeriodResponse(saved);
    }

    @Transactional
    public List<com.est.grademanagement.dto.response.ClaimPeriodResponse> getActiveClaimPeriods() {
        autoCloseExpiredPeriods();
        LocalDateTime now = LocalDateTime.now();
        return claimPeriodRepository.findByIsActiveTrue().stream()
                .filter(p -> now.isAfter(p.getOpenDate()))
                .map(this::toPeriodResponse).toList();
    }

    public String getRetakeClaimStatus(Long semesterId) {
        LocalDateTime now = LocalDateTime.now();
        return claimPeriodRepository.findBySemesterId(semesterId).stream()
                .filter(cp -> cp.getType() == GradePeriodType.RETAKE)
                .findFirst()
                .map(cp -> (Boolean.TRUE.equals(cp.getIsActive()) && now.isBefore(cp.getCloseDate()))
                        ? "ACTIVE" : "CLOSED")
                .orElse("NONE");
    }

    @Transactional
    public List<com.est.grademanagement.dto.response.ClaimPeriodResponse> getAllClaimPeriods() {
        autoCloseExpiredPeriods();
        return claimPeriodRepository.findAll().stream()
                .map(this::toPeriodResponse).toList();
    }

    private void autoCloseExpiredPeriods() {
        LocalDateTime now = LocalDateTime.now();
        List<ClaimPeriod> expired = claimPeriodRepository.findByIsActiveTrue().stream()
                .filter(p -> now.isAfter(p.getCloseDate()))
                .toList();
        if (!expired.isEmpty()) {
            expired.forEach(p -> p.setIsActive(false));
            claimPeriodRepository.saveAll(expired);
            expired.forEach(p -> {
                try {
                    notifyClaimPeriodClosed(p);
                } catch (Exception e) {
                    log.error("Failed to send close notifications for claim period {}: {}", p.getId(), e.getMessage());
                }
                try {
                    remindUnrespondedClaims(p);
                } catch (Exception e) {
                    log.error("Failed to send reminder notifications for claim period {}: {}", p.getId(), e.getMessage());
                }
            });
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteClaimPeriod(Long periodId) {
        ClaimPeriod period = claimPeriodRepository.findById(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("ClaimPeriod", periodId));
        workflow.requireBeforeDeliberation(workflow.lockSemester(period.getSemester().getId()));
        LocalDateTime now = LocalDateTime.now();
        boolean stillActive = Boolean.TRUE.equals(period.getIsActive())
                && now.isBefore(period.getCloseDate());
        if (stillActive) {
            throw new BusinessException("Impossible de supprimer une période de réclamation active. Clôturez-la d'abord.");
        }
        if (period.getType() == GradePeriodType.NORMAL) {
            boolean retakeClaimExists = claimPeriodRepository.findBySemesterId(period.getSemester().getId())
                    .stream()
                    .anyMatch(cp -> cp.getType() == GradePeriodType.RETAKE);
            if (retakeClaimExists) {
                throw new BusinessException(
                        "Impossible de supprimer la période de réclamation normale : supprimez d'abord la période de réclamation de rattrapage du semestre \""
                        + period.getSemester().getName() + "\".");
            }
            boolean retakeGradePeriodExists = gradePeriodRepository.findBySemesterId(period.getSemester().getId())
                    .stream()
                    .anyMatch(gp -> gp.getType() == GradePeriodType.RETAKE);
            if (retakeGradePeriodExists) {
                throw new BusinessException(
                        "Impossible de supprimer la période de réclamation normale : une période de saisie de rattrapage existe pour le semestre \""
                        + period.getSemester().getName() + "\". La réclamation normale est obligatoire dans ce cas.");
            }
        }
        claimPeriodRepository.delete(period);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public com.est.grademanagement.dto.response.ClaimPeriodResponse closeClaimPeriod(Long periodId) {
        ClaimPeriod period = claimPeriodRepository.findById(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("ClaimPeriod", periodId));
        workflow.lockSemester(period.getSemester().getId());
        period.setIsActive(false);
        ClaimPeriod saved = claimPeriodRepository.save(period);
        notifyClaimPeriodClosed(saved);
        try {
            remindUnrespondedClaims(saved);
        } catch (Exception e) {
            log.error("Failed to send reminder notifications for claim period {}: {}", saved.getId(), e.getMessage());
        }
        return toPeriodResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public com.est.grademanagement.dto.response.ClaimPeriodResponse extendClaimPeriod(Long periodId, ExtendClaimPeriodRequest request) {
        ClaimPeriod period = claimPeriodRepository.findById(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("ClaimPeriod", periodId));
        if (request.getCloseDate().isBefore(request.getOpenDate())) {
            throw new BusinessException("La date de fermeture doit être après la date d'ouverture.");
        }
        var semesterForUpdate = workflow.lockSemester(period.getSemester().getId());
        workflow.requireBeforeDeliberation(semesterForUpdate);
        workflow.requireGradingClosed(semesterForUpdate.getId(), period.getType());
        if (period.getType() == GradePeriodType.NORMAL) {
            boolean retakeClaimExists = gradePeriodRepository.findBySemesterIdAndType(
                    semesterForUpdate.getId(), GradePeriodType.RETAKE).isPresent();
            if (retakeClaimExists) {
                throw new BusinessException(
                        "Impossible de prolonger la période de réclamation normale : une période de réclamation de rattrapage existe déjà pour le semestre \""
                        + period.getSemester().getName() + "\".");
            }
        }
        period.setOpenDate(request.getOpenDate());
        period.setCloseDate(request.getCloseDate());
        period.setIsActive(true);
        ClaimPeriod saved = claimPeriodRepository.save(period);

        // Notify stakeholders about the reopening
        Semester semester = saved.getSemester();
        String sessionLabel = saved.getType() == GradePeriodType.RETAKE ? "rattrapage" : "normale";
        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy à HH:mm");
        String until = request.getCloseDate().format(fmt);

        String studentMsg = "La période de réclamation (" + sessionLabel + ") du semestre \""
                + semester.getName() + "\" a été prolongée. Vous pouvez soumettre des réclamations jusqu'au " + until + ".";
        String teacherMsg = "La période de réclamation (" + sessionLabel + ") du semestre \""
                + semester.getName() + "\" a été prolongée. Des réclamations peuvent être transmises sur vos modules jusqu'au " + until + ".";
        String chefMsg = "La période de réclamation (" + sessionLabel + ") du semestre \""
                + semester.getName() + "\" a été prolongée jusqu'au " + until + ". Les étudiants peuvent soumettre des réclamations.";

        if (saved.getType() == GradePeriodType.RETAKE) {
            // Uniquement les acteurs concernés par un status RETAKE
            List<Grade> retakeGrades = gradeRepository.findBySemesterIdAndStatus(semester.getId(), GradeStatus.RETAKE);

            List<User> retakeStudentUsers = retakeGrades.stream()
                    .map(g -> g.getStudent().getUser()).distinct().toList();
            notificationService.sendBatch(retakeStudentUsers, NotificationType.CLAIM_PERIOD_OPEN, studentMsg);

            List<User> retakeTeacherUsers = retakeGrades.stream()
                    .flatMap(g -> teacherModuleRepository
                            .findByModuleIdAndGroupId(g.getModule().getId(), g.getStudent().getGroup().getId())
                            .stream().map(tm -> tm.getTeacher().getUser()))
                    .distinct().toList();
            notificationService.sendBatch(retakeTeacherUsers, NotificationType.CLAIM_PERIOD_OPEN, teacherMsg);

            // Chefs : département a des modules RETAKE (cond. 1) OU chef affecté à un module RETAKE (cond. 2)
            java.util.Set<User> retakeChefSet = new java.util.HashSet<>();
            retakeGrades.stream()
                    .map(g -> g.getModule().getDepartment())
                    .distinct()
                    .filter(d -> d.getHeadTeacher() != null && d.getHeadTeacher().getUser() != null)
                    .map(d -> d.getHeadTeacher().getUser())
                    .forEach(retakeChefSet::add);
            retakeTeacherUsers.stream()
                    .filter(u -> u.getRole() == Role.ROLE_HEAD_OF_DEPARTMENT)
                    .forEach(retakeChefSet::add);
            notificationService.sendBatch(new java.util.ArrayList<>(retakeChefSet), NotificationType.CLAIM_PERIOD_OPEN, chefMsg);
        } else {
            List<User> studentUsers = studentRepository
                    .findAllStudentsByAcademicYearId(semester.getAcademicYear().getId())
                    .stream().map(s -> s.getUser()).toList();
            notificationService.sendBatch(studentUsers, NotificationType.CLAIM_PERIOD_OPEN, studentMsg);

            List<Long> moduleIds = moduleRepository.findBySemesterId(semester.getId())
                    .stream().map(Module::getId).toList();
            if (!moduleIds.isEmpty()) {
                List<User> teacherUsers = teacherModuleRepository.findDistinctUsersByModuleIds(moduleIds);
                notificationService.sendBatch(teacherUsers, NotificationType.CLAIM_PERIOD_OPEN, teacherMsg);

                List<Long> deptIds = teacherModuleRepository.findDistinctModuleGroupPairs(moduleIds)
                        .stream().map(r -> (Long) r[4]).distinct().toList();
                List<User> chefUsers = new java.util.ArrayList<>();
                departmentRepository.findAllById(deptIds).forEach(dept -> {
                    if (dept.getHeadTeacher() != null && dept.getHeadTeacher().getUser() != null) {
                        chefUsers.add(dept.getHeadTeacher().getUser());
                    }
                });
                notificationService.sendBatch(chefUsers, NotificationType.CLAIM_PERIOD_OPEN, chefMsg);
            }
        }

        String adminMsg = "La période de réclamation (" + sessionLabel + ") du semestre \""
                + semester.getName() + "\" a été prolongée jusqu'au " + until + ".";
        notificationService.sendBatch(userRepository.findByRole(Role.ROLE_ADMIN),
                NotificationType.CLAIM_PERIOD_OPEN, adminMsg);

        return toPeriodResponse(saved);
    }

    private void remindUnrespondedClaims(ClaimPeriod period) {
        List<Claim> unresolved = claimRepository.findByClaimPeriodId(period.getId()).stream()
                .filter(c -> c.getStatus() == ClaimStatus.PENDING || c.getStatus() == ClaimStatus.UNDER_REVIEW)
                .toList();
        if (unresolved.isEmpty()) return;

        List<User> admins = userRepository.findByRole(Role.ROLE_ADMIN);

        for (Claim claim : unresolved) {
            String student = claim.getStudent().getFirstName() + " " + claim.getStudent().getLastName()
                    + " (" + claim.getStudent().getCne() + ")";
            String moduleName = claim.getModule().getName();
            Module module = claim.getModule();

            if (claim.getStatus() == ClaimStatus.PENDING) {
                // Notif étudiant — réclamation non traitée
                notificationService.send(claim.getStudent().getUser(), NotificationType.CLAIM_REMINDER,
                        "Votre réclamation sur le module " + moduleName
                        + " n'a pas encore été traitée par le chef de filière."
                        + " La période de réclamation est terminée.");
                // Chef n'a pas encore transmis
                if (module.getDepartment() != null && module.getDepartment().getHeadTeacher() != null
                        && module.getDepartment().getHeadTeacher().getUser() != null) {
                    Teacher chef = module.getDepartment().getHeadTeacher();
                    String chefName = chef.getFirstName() + " " + chef.getLastName();
                    notificationService.send(chef.getUser(), NotificationType.CLAIM_REMINDER,
                            "Réclamation non transmise — La période de réclamation est terminée."
                            + " La réclamation de " + student + " sur le module " + moduleName
                            + " n'a pas été transmise à l'enseignant. Veuillez la traiter.");
                    admins.forEach(a -> notificationService.send(a, NotificationType.CLAIM_REMINDER,
                            chefName + " n'a pas transmis la réclamation de " + student
                            + " pour le module " + moduleName + "."));
                }
            } else {
                // Notif étudiant — réclamation sans réponse enseignant
                notificationService.send(claim.getStudent().getUser(), NotificationType.CLAIM_REMINDER,
                        "Votre réclamation sur le module " + moduleName
                        + " n'a pas encore reçu de réponse de l'enseignant."
                        + " La période de réclamation est terminée.");
                // Enseignant n'a pas encore répondu (UNDER_REVIEW)
                Long groupId = claim.getStudent().getGroup() != null
                        ? claim.getStudent().getGroup().getId() : null;
                List<Teacher> teachers = teacherModuleRepository.findByModuleId(module.getId()).stream()
                        .filter(tm -> groupId == null || tm.getGroup().getId().equals(groupId))
                        .map(tm -> tm.getTeacher())
                        .distinct()
                        .toList();

                teachers.forEach(teacher -> {
                    String teacherName = teacher.getFirstName() + " " + teacher.getLastName();
                    notificationService.send(teacher.getUser(), NotificationType.CLAIM_REMINDER,
                            "Réclamation sans réponse — La période de réclamation est terminée."
                            + " Vous n'avez pas encore répondu à la réclamation de " + student
                            + " sur le module " + moduleName + ".");
                    admins.forEach(a -> notificationService.send(a, NotificationType.CLAIM_REMINDER,
                            teacherName + " n'a pas répondu à la réclamation de " + student
                            + " pour le module " + moduleName + "."));
                });

                // Chef de filière
                if (module.getDepartment() != null && module.getDepartment().getHeadTeacher() != null
                        && module.getDepartment().getHeadTeacher().getUser() != null) {
                    Teacher chef = module.getDepartment().getHeadTeacher();
                    boolean chefIsTeacher = teachers.stream().anyMatch(t -> t.getId().equals(chef.getId()));
                    if (!chefIsTeacher) {
                        // Cas 1 : chef uniquement superviseur
                        notificationService.send(chef.getUser(), NotificationType.CLAIM_REMINDER,
                                "Réclamation sans réponse dans votre filière — La période de réclamation est terminée."
                                + " La réclamation de " + student + " sur le module " + moduleName
                                + " n'a pas encore reçu de réponse de l'enseignant.");
                    } else {
                        // Cas 2 : chef est aussi l'enseignant → deux notifs
                        notificationService.send(chef.getUser(), NotificationType.CLAIM_REMINDER,
                                "Réclamation sans réponse dans votre filière — La période est terminée."
                                + " La réclamation de " + student + " sur le module " + moduleName
                                + " dans votre filière n'a pas encore reçu de réponse.");
                        notificationService.send(chef.getUser(), NotificationType.CLAIM_REMINDER,
                                "Réclamation sans réponse sur votre module — La période est terminée."
                                + " Vous n'avez pas encore répondu à la réclamation de " + student
                                + " sur le module " + moduleName + ".");
                    }
                }
            }
        }
    }

    private void notifyClaimPeriodClosed(ClaimPeriod period) {
        String sessionLabel = period.getType() == GradePeriodType.RETAKE ? "rattrapage" : "normale";
        String semName = period.getSemester().getName();
        Long semId = period.getSemester().getId();
        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy à HH:mm");
        String closedAt = period.getCloseDate().format(fmt);

        // ── Étudiants ────────────────────────────────────────────────────────
        String studentMsg = "La période de réclamation (" + sessionLabel + ") du semestre \""
                + semName + "\" est terminée le " + closedAt + ". Aucune nouvelle réclamation ne peut être soumise.";
        List<User> studentUsers = studentRepository
                .findAllStudentsByAcademicYearId(period.getSemester().getAcademicYear().getId())
                .stream().map(s -> s.getUser()).toList();
        notificationService.sendBatch(studentUsers, NotificationType.CLAIM_PERIOD_CLOSED, studentMsg);

        List<Object[]> pairs = teacherModuleRepository.findDistinctModuleGroupPairs(
                moduleRepository.findBySemesterId(semId).stream().map(Module::getId).toList());

        if (!pairs.isEmpty()) {
            // ── Enseignants ──────────────────────────────────────────────────
            List<Long> moduleIds = pairs.stream().map(r -> (Long) r[0]).distinct().toList();
            String teacherMsg = "La période de réclamation (" + sessionLabel + ") du semestre \""
                    + semName + "\" est clôturée le " + closedAt + ". Aucune réclamation supplémentaire ne sera transmise.";
            List<User> teacherUsers = teacherModuleRepository.findDistinctUsersByModuleIds(moduleIds);
            notificationService.sendBatch(teacherUsers, NotificationType.CLAIM_PERIOD_CLOSED, teacherMsg);

            // ── Chefs de filière ─────────────────────────────────────────────
            List<Long> deptIds = pairs.stream().map(r -> (Long) r[4]).distinct().toList();
            List<User> chefUsers = new java.util.ArrayList<>();
            departmentRepository.findAllById(deptIds).forEach(dept -> {
                if (dept.getHeadTeacher() != null && dept.getHeadTeacher().getUser() != null) {
                    chefUsers.add(dept.getHeadTeacher().getUser());
                }
            });
            notificationService.sendBatch(chefUsers, NotificationType.CLAIM_PERIOD_CLOSED,
                    "La période de réclamation (" + sessionLabel + ") du semestre \"" + semName
                    + "\" est clôturée le " + closedAt + ". Traitez les réclamations en cours.");
        }

        // ── Admins ───────────────────────────────────────────────────────────
        String adminMsg = "La période de réclamation (" + sessionLabel + ") du semestre \""
                + semName + "\" est clôturée le " + closedAt + ".";
        notificationService.sendBatch(userRepository.findByRole(Role.ROLE_ADMIN),
                NotificationType.CLAIM_PERIOD_CLOSED, adminMsg);

        // ── Si période RETAKE : rappel délibération obligatoire ──────────────
        if (period.getType() == GradePeriodType.RETAKE) {
            String deliMsg = "La période de réclamation de rattrapage du semestre \""
                    + semName + "\" est terminée. Une délibération finale de rattrapage est maintenant requise.";
            notificationService.sendBatch(userRepository.findByRole(Role.ROLE_ADMIN),
                    NotificationType.DELIBERATION_DONE, deliMsg);
            if (!pairs.isEmpty()) {
                List<Long> retakeDeptIds = pairs.stream().map(r -> (Long) r[4]).distinct().toList();
                List<User> retakeChefUsers = new java.util.ArrayList<>();
                departmentRepository.findAllById(retakeDeptIds).forEach(dept -> {
                    if (dept.getHeadTeacher() != null && dept.getHeadTeacher().getUser() != null) {
                        retakeChefUsers.add(dept.getHeadTeacher().getUser());
                    }
                });
                notificationService.sendBatch(retakeChefUsers, NotificationType.DELIBERATION_DONE, deliMsg);
            }
        }
    }

    // ─────────────────────────────────────────────
    // SCHEDULER — close expired claims at 02:00
    // ─────────────────────────────────────────────

    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void closeExpiredClaims() {
        log.info("Running scheduled task: close expired claims");
        LocalDateTime now = LocalDateTime.now();

        // Deactivate expired claim periods
        claimPeriodRepository.findAll().stream()
                .filter(p -> Boolean.TRUE.equals(p.getIsActive()) && now.isAfter(p.getCloseDate()))
                .forEach(p -> {
                    p.setIsActive(false);
                    claimPeriodRepository.save(p);
                    log.info("Deactivated claim period {} for semester {}", p.getId(),
                            p.getSemester().getId());
                    notifyClaimPeriodClosed(p);
                });

        // Close PENDING claims in now-expired periods
        claimRepository.findByStatus(ClaimStatus.PENDING).stream()
                .filter(c -> c.getClaimPeriod() != null
                        && now.isAfter(c.getClaimPeriod().getCloseDate()))
                .forEach(c -> {
                    c.setStatus(ClaimStatus.CLOSED);
                    claimRepository.save(c);
                    notificationService.send(c.getStudent().getUser(),
                            NotificationType.CLAIM_CLOSED,
                            "Votre réclamation pour " + c.getModule().getName()
                                    + " a été clôturée (période expirée)");
                    log.info("Auto-closed claim {} (period expired)", c.getId());
                });
    }

    // ─────────────────────────────────────────────
    // HELPERS
    // ─────────────────────────────────────────────

    private Claim findById(Long id) {
        return claimRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Claim", id));
    }

    private void validateStatus(Claim claim, ClaimStatus... allowed) {
        for (ClaimStatus s : allowed) {
            if (claim.getStatus() == s) return;
        }
        throw new BusinessException("Cette réclamation n'est plus disponible pour cette opération (statut actuel : " + claim.getStatus() + "). Elle a peut-être été clôturée automatiquement.");
    }

    private long countByStatus(List<Claim> claims, ClaimStatus status) {
        return claims.stream().filter(c -> c.getStatus() == status).count();
    }

    private ClaimResponse toResponse(Claim c) {
        return ClaimResponse.builder()
                .id(c.getId())
                .studentId(c.getStudent().getId())
                .studentName(c.getStudent().getFirstName() + " " + c.getStudent().getLastName())
                .studentCne(c.getStudent().getCne())
                .gradeId(c.getGrade().getId())
                .moduleId(c.getModule().getId())
                .moduleName(c.getModule().getName())
                .semesterId(c.getSemester().getId())
                .semesterName(c.getSemester().getName())
                .type(c.getType())
                .description(c.getDescription())
                .requestedGrade(c.getRequestedGrade())
                .teacherComment(c.getTeacherComment())
                .teacherDecision(c.getTeacherDecision())
                .teacherReviewedAt(c.getTeacherReviewedAt())
                .headComment(c.getHeadComment())
                .headDecision(c.getHeadDecision())
                .headReviewedAt(c.getHeadReviewedAt())
                .oldGrade(c.getOldGrade())
                .newGrade(c.getNewGrade())
                .correctionAppliedAt(c.getCorrectionAppliedAt())
                .status(c.getStatus())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build();
    }

    private com.est.grademanagement.dto.response.ClaimPeriodResponse toPeriodResponse(ClaimPeriod p) {
        return com.est.grademanagement.dto.response.ClaimPeriodResponse.builder()
                .id(p.getId())
                .semesterId(p.getSemester().getId())
                .semesterName(p.getSemester().getName())
                .type(p.getType())
                .openDate(p.getOpenDate())
                .closeDate(p.getCloseDate())
                .isActive(p.getIsActive())
                .createdAt(p.getCreatedAt())
                .build();
    }
}
