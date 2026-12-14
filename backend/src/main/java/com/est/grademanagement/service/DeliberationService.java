package com.est.grademanagement.service;

import com.est.grademanagement.dto.response.DeliberationPVResponse;
import com.est.grademanagement.dto.response.DeliberationResponse;
import com.est.grademanagement.dto.response.GradeResponse;
import com.est.grademanagement.dto.response.SemesterDeliberationSummary;
import com.est.grademanagement.entity.*;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.enums.DeliberationResult;
import com.est.grademanagement.enums.DeliberationStatus;
import com.est.grademanagement.enums.NotificationType;
import com.est.grademanagement.enums.Role;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.*;
import com.est.grademanagement.util.PdfGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DeliberationService {

    private final DeliberationRepository deliberationRepository;
    private final DeliberationPVRepository deliberationPVRepository;
    private final SemesterRepository semesterRepository;
    private final StudentRepository studentRepository;
    private final GradeRepository gradeRepository;
    private final ModuleRepository moduleRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final SemesterWorkflowService workflow;
    private final AcademicResultAccess access;
    private final NotificationService notificationService;
    private final PdfGenerator pdfGenerator;
    private final ObjectMapper objectMapper;

    private static final BigDecimal TEN = new BigDecimal("10");
    private static final BigDecimal FOUR = new BigDecimal("4");

    // ─────────────────────────────────────────────
    // CORE BUSINESS LOGIC
    // ─────────────────────────────────────────────

    /**
     * Σ(NF_final × coef_module) / Σ(coef_module)
     * Only grades with non-null nf_final are included.
     */
    private BigDecimal calculateSemesterAverage(List<Grade> grades) {
        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal totalCoef = BigDecimal.ZERO;

        for (Grade grade : grades) {
            if (grade.getNfFinal() == null) continue;
            BigDecimal coef = grade.getModule().getCoefModule();
            weightedSum = weightedSum.add(grade.getNfFinal().multiply(coef));
            totalCoef = totalCoef.add(coef);
        }

        if (totalCoef.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }

        return weightedSum.divide(totalCoef, 2, RoundingMode.HALF_UP);
    }

    /**
     * Compensation: average ≥ 10 AND no module with NF_final < 4.
     */
    public boolean canApplyCompensation(BigDecimal average, List<Grade> grades) {
        if (average.compareTo(TEN) < 0) return false;
        return grades.stream()
                .filter(g -> g.getNfFinal() != null)
                .noneMatch(g -> g.getNfFinal().compareTo(FOUR) < 0);
    }

    /**
     * VALIDATED  : average ≥ 10 AND all NF_final ≥ 10
     * COMPENSATED: average ≥ 10 AND no NF_final < 4 (but at least one < 10)
     * FAILED     : average < 10 OR at least one NF_final < 4
     */
    public DeliberationResult determineResult(BigDecimal average, List<Grade> grades) {
        List<Grade> gradedList = grades.stream()
                .filter(g -> g.getNfFinal() != null)
                .toList();

        boolean hasFailedModule = gradedList.stream()
                .anyMatch(g -> g.getNfFinal().compareTo(FOUR) < 0);

        if (hasFailedModule || average.compareTo(TEN) < 0) {
            return DeliberationResult.FAILED;
        }

        boolean allValidated = gradedList.stream()
                .allMatch(g -> g.getNfFinal().compareTo(TEN) >= 0);

        return allValidated ? DeliberationResult.VALIDATED : DeliberationResult.COMPENSATED;
    }

    // ─────────────────────────────────────────────
    // PROCESS DELIBERATION (whole semester batch)
    // ─────────────────────────────────────────────

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SemesterDeliberationSummary processDeliberation(Long semesterId, String validatedByUsername) {
        User head = userRepository.findByUsername(validatedByUsername)
                .orElseThrow(() -> new AccessDeniedException("Compte introuvable."));
        Department department = access.headDepartment(head);
        Semester semester = workflow.lockSemester(semesterId);
        workflow.requireUnpublished(semester);
        workflow.requireReady(semesterId);
        List<Student> students = departmentStudents(department, semester);

        if (students.isEmpty()) {
            throw new BusinessException("No students found for semester " + semester.getName());
        }

        Set<Long> studentIds = new HashSet<>(students.stream().map(Student::getId).toList());
        if (deliberationRepository.findBySemesterId(semesterId).stream()
                .anyMatch(d -> studentIds.contains(d.getStudent().getId()))) {
            throw new BusinessException("La délibération a déjà été lancée pour votre filière.",
                    org.springframework.http.HttpStatus.CONFLICT);
        }
        checkAllGradesComplete(semester, department, students);

        List<DeliberationResponse> results = new ArrayList<>();
        int validated = 0, compensated = 0, failed = 0;

        for (Student student : students) {
            DeliberationResponse response = processStudentDeliberation(student, semester);
            results.add(response);
            switch (response.getResult()) {
                case VALIDATED   -> validated++;
                case COMPENSATED -> compensated++;
                case FAILED      -> failed++;
            }
        }

        return SemesterDeliberationSummary.builder()
                .semesterId(semester.getId())
                .semesterName(semester.getName())
                .totalStudents(students.size())
                .validated(validated)
                .compensated(compensated)
                .failed(failed)
                .deliberations(results)
                .build();
    }

    private DeliberationResponse processStudentDeliberation(Student student, Semester semester) {
        List<Grade> grades = departmentGrades(student, semester);
        BigDecimal average = calculateSemesterAverage(grades);
        DeliberationResult result = determineResult(average, grades);
        boolean compensated = result == DeliberationResult.COMPENSATED;

        Deliberation deliberation = deliberationRepository
                .findByStudentIdAndSemesterId(student.getId(), semester.getId())
                .orElse(Deliberation.builder()
                        .student(student)
                        .semester(semester)
                        .build());

        if (deliberation.getStatus() == DeliberationStatus.LOCKED) {
            throw new BusinessException("Deliberation is locked for student " + student.getCne());
        }

        deliberation.setSemesterAverage(average);
        deliberation.setIsCompensated(compensated);
        deliberation.setResult(result);
        deliberation.setStatus(DeliberationStatus.IN_PROGRESS);
        deliberation.setDeliberationDate(LocalDate.now());
        deliberation.setValidatedBy(null);

        Deliberation saved = deliberationRepository.save(deliberation);
        return toResponse(saved, grades);
    }

    // ─────────────────────────────────────────────
    // DELETE
    // ─────────────────────────────────────────────

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteDeliberation(Long id) {
        Deliberation d = findById(id);
        workflow.requireUnpublished(workflow.lockSemester(d.getSemester().getId()));
        access.requireStudentScope(access.currentUser(), d.getStudent());
        deliberationPVRepository.deleteByDeliberationId(id);
        deliberationRepository.delete(d);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteAllBySemester(Long semesterId) {
        workflow.requireUnpublished(workflow.lockSemester(semesterId));
        for (Deliberation deliberation : visibleSemesterResults(semesterId)) {
            deliberationPVRepository.deleteByDeliberationId(deliberation.getId());
            deliberationRepository.delete(deliberation);
        }
    }

    // ─────────────────────────────────────────────
    // VALIDATE / LOCK
    // ─────────────────────────────────────────────

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DeliberationResponse validateDeliberation(Long deliberationId) {
        Deliberation deliberation = findById(deliberationId);
        User head = access.currentUser();
        Department department = access.headDepartment(head);
        access.requireStudentScope(head, deliberation.getStudent());
        Semester semester = workflow.lockSemester(deliberation.getSemester().getId());
        workflow.requireUnpublished(semester);
        workflow.requireReady(semester.getId());
        var students = departmentStudents(department, semester);
        if (students.stream().noneMatch(student -> student.getId().equals(deliberation.getStudent().getId()))) {
            throw new AccessDeniedException("Cet étudiant n’est pas inscrit dans votre filière pour ce semestre.");
        }
        checkAllGradesComplete(semester, department, students);
        validateAndLock(deliberation, head);
        return toResponse(deliberation, loadGrades(deliberation));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void validateAllBySemester(Long semesterId, String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Department department = access.headDepartment(user);
        Semester semester = workflow.lockSemester(semesterId);
        workflow.requireUnpublished(semester);
        workflow.requireReady(semesterId);
        List<Student> students = departmentStudents(department, semester);
        if (students.isEmpty()) throw new BusinessException("Aucun étudiant pour cette filière et ce semestre.");
        Map<Long, Deliberation> results = resultsByStudent(semesterId);
        if (students.stream().anyMatch(student -> !results.containsKey(student.getId()))) {
            throw new BusinessException("Lancez d’abord la délibération pour tous les étudiants de la filière.");
        }
        checkAllGradesComplete(semester, department, students);
        students.forEach(student -> validateAndLock(results.get(student.getId()), user));
    }

    private void validateAndLock(Deliberation deliberation, User head) {
        if (deliberation.getResult() == null) {
            throw new BusinessException("Lancez la délibération avant de la valider.");
        }
        if (approvedBy(deliberation, head.getId())) return;
        deliberation.setValidatedBy(head);
        deliberation.setStatus(DeliberationStatus.VALIDATED);
        generatePVInternal(deliberation, head);
    }

    // ─────────────────────────────────────────────
    // QUERIES
    // ─────────────────────────────────────────────

    public List<DeliberationResponse> getBySemester(Long semesterId) {
        return visibleSemesterResults(semesterId).stream()
                .map(d -> toResponse(d, loadGrades(d)))
                .toList();
    }

    public List<DeliberationResponse> getByStudent(Long studentId) {
        User actor = access.currentUser();
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Étudiant", studentId));
        access.requireStudentScope(actor, student);
        return deliberationRepository.findByStudentId(studentId).stream()
                .filter(d -> actor.getRole() != Role.ROLE_STUDENT || isPublished(d))
                .map(d -> toResponse(d, loadGrades(d)))
                .toList();
    }

    public DeliberationResponse getById(Long deliberationId) {
        Deliberation d = findById(deliberationId);
        requireVisible(d);
        return toResponse(d, loadGrades(d));
    }

    // ─────────────────────────────────────────────
    // PV GENERATION
    // ─────────────────────────────────────────────

    @Transactional
    public DeliberationPVResponse generatePV(Long deliberationId, String generatedByUsername) {
        Deliberation deliberation = findById(deliberationId);
        requireVisible(deliberation);
        if (deliberation.getStatus() != DeliberationStatus.LOCKED) {
            throw new BusinessException("Le chef de filière doit d’abord valider la délibération.");
        }
        var existing = deliberationPVRepository.findByDeliberationId(deliberationId);
        if (existing.isPresent()) return toPVResponse(existing.get());
        User generatedBy = userRepository.findByUsername(generatedByUsername)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        DeliberationPV saved = generatePVInternal(deliberation, generatedBy);
        return toPVResponse(saved);
    }

    private DeliberationPV generatePVInternal(Deliberation deliberation, User generatedBy) {
        List<Grade> grades = loadGrades(deliberation);
        Map<String, Object> snapshot = buildSnapshot(deliberation, grades);
        String snapshotJson;
        try {
            snapshotJson = objectMapper.writeValueAsString(snapshot);
        } catch (Exception e) {
            throw new BusinessException("Failed to serialize PV snapshot");
        }
        String hash = sha256(snapshotJson);

        DeliberationPV pv = deliberationPVRepository.findByDeliberationId(deliberation.getId())
                .orElse(DeliberationPV.builder().deliberation(deliberation).build());
        pv.setGeneratedBy(generatedBy);
        pv.setContentSnapshot(snapshotJson);
        pv.setSignatureHash(hash);
        DeliberationPV saved = deliberationPVRepository.save(pv);

        if (deliberation.getStatus() == DeliberationStatus.VALIDATED) {
            deliberation.setStatus(DeliberationStatus.LOCKED);
            deliberationRepository.save(deliberation);
        }
        return saved;
    }

    public DeliberationPVResponse getPV(Long deliberationId) {
        requireVisible(findById(deliberationId));
        DeliberationPV pv = deliberationPVRepository.findByDeliberationId(deliberationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No PV found for deliberation " + deliberationId));
        return toPVResponse(pv);
    }

    public byte[] generatePVPdf(Long deliberationId) {
        Deliberation deliberation = findById(deliberationId);
        requireVisible(deliberation);
        DeliberationPV pv = deliberationPVRepository.findByDeliberationId(deliberationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No PV found for deliberation " + deliberationId));
        List<Grade> grades = loadGrades(deliberation);
        return pdfGenerator.generateDeliberationPV(deliberation, grades, pv.getSignatureHash());
    }

    // ─────────────────────────────────────────────
    // PRE-CHECKS AND PUBLICATION
    // ─────────────────────────────────────────────

    private List<Student> departmentStudents(Department department, Semester semester) {
        if (!department.getAcademicYear().getId().equals(semester.getAcademicYear().getId())) {
            throw new AccessDeniedException("Ce semestre n’appartient pas à l’année de votre filière.");
        }
        return studentRepository.findByDepartmentIdAndAcademicYearId(
                department.getId(), semester.getAcademicYear().getId());
    }

    private void checkAllGradesComplete(Semester semester, Department department, List<Student> students) {
        List<Module> modules = moduleRepository.findBySemesterId(semester.getId()).stream()
                .filter(module -> module.getDepartment().getId().equals(department.getId()))
                .toList();
        if (modules.isEmpty()) throw new BusinessException("Aucun module pour cette filière et ce semestre.");

        Set<Long> studentIds = new HashSet<>(students.stream().map(Student::getId).toList());
        Map<Long, Set<Long>> complete = new HashMap<>();
        for (Grade grade : gradeRepository.findAllBySemesterId(semester.getId())) {
            if (studentIds.contains(grade.getStudent().getId()) && grade.getNfFinal() != null
                    && grade.getCcGrade() != null && grade.getEfGrade() != null
                    && (!Boolean.TRUE.equals(grade.getModule().getHasTp()) || grade.getTpGrade() != null)) {
                complete.computeIfAbsent(grade.getModule().getId(), ignored -> new HashSet<>())
                        .add(grade.getStudent().getId());
            }
        }
        List<String> incomplete = new ArrayList<>();
        for (Module module : modules) {
            int count = complete.getOrDefault(module.getId(), Set.of()).size();
            if (count != students.size()) {
                incomplete.add(module.getName() + " (" + count + "/" + students.size() + " notés)");
            }
        }
        if (!incomplete.isEmpty()) {
            throw new BusinessException("Notes manquantes : " + String.join(" | ", incomplete));
        }
    }

    public Map<String, Object> publicationStatus(Long semesterId) {
        Semester semester = semesterRepository.findById(semesterId)
                .orElseThrow(() -> new ResourceNotFoundException("Semestre", semesterId));
        var status = new LinkedHashMap<String, Object>();
        boolean published = semester.getResultsPublishedAt() != null;
        status.put("published", published);
        boolean phaseReady = true;
        if (!published) {
            try {
                workflow.requireReady(semesterId);
            } catch (BusinessException ex) {
                status.put("phaseBlocker", ex.getMessage());
                phaseReady = false;
            }
        }
        if (access.currentUser().getRole() == Role.ROLE_ADMIN) {
            var candidates = publicationCandidates(semester);
            var missing = missingDepartments(semesterId, candidates);
            status.put("missingDepartments", missing);
            status.put("canPublish", !published && phaseReady && !candidates.isEmpty() && missing.isEmpty());
        }
        return status;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void publish(Long semesterId) {
        User admin = access.currentUser();
        if (admin.getRole() != Role.ROLE_ADMIN) throw new AccessDeniedException("Publication réservée à l’administration.");
        Semester semester = workflow.lockSemester(semesterId);
        if (semester.getResultsPublishedAt() != null) return;
        workflow.requireReady(semesterId);

        var candidates = publicationCandidates(semester);
        if (candidates.isEmpty()) throw new BusinessException("Aucun étudiant inscrit pour ce semestre.");
        var missing = missingDepartments(semesterId, candidates);
        if (!missing.isEmpty()) {
            throw new BusinessException("Filières en attente de validation : " + String.join(" | ", missing));
        }
        candidates.forEach((department, students) -> checkAllGradesComplete(semester, department, students));

        semester.setResultsPublishedAt(LocalDateTime.now());
        var recipients = candidates.values().stream().flatMap(Collection::stream).map(Student::getUser).toList();
        notificationService.sendBatch(recipients, NotificationType.DELIBERATION_DONE,
                "Vos résultats et votre relevé de notes pour le semestre " + semester.getName() + " sont disponibles.");
    }

    private Map<Department, List<Student>> publicationCandidates(Semester semester) {
        var candidates = new LinkedHashMap<Department, List<Student>>();
        for (Department department : departmentRepository.findByAcademicYearId(semester.getAcademicYear().getId())) {
            var students = departmentStudents(department, semester);
            if (!students.isEmpty()) candidates.put(department, students);
        }
        return candidates;
    }

    private List<String> missingDepartments(Long semesterId, Map<Department, List<Student>> candidates) {
        var results = resultsByStudent(semesterId);
        var missing = new ArrayList<String>();
        candidates.forEach((department, students) -> {
            Teacher head = department.getHeadTeacher();
            if (head == null || students.stream().anyMatch(student ->
                    !approvedBy(results.get(student.getId()), head.getUser().getId()))) {
                missing.add(department.getCode() + " — " + department.getName());
            }
        });
        return missing;
    }

    private boolean approvedBy(Deliberation result, Long userId) {
        return result != null && result.getResult() != null && result.getStatus() == DeliberationStatus.LOCKED
                && result.getValidatedBy() != null && userId.equals(result.getValidatedBy().getId());
    }

    private Map<Long, Deliberation> resultsByStudent(Long semesterId) {
        var results = new HashMap<Long, Deliberation>();
        deliberationRepository.findBySemesterId(semesterId)
                .forEach(result -> results.put(result.getStudent().getId(), result));
        return results;
    }

    private List<Deliberation> visibleSemesterResults(Long semesterId) {
        User actor = access.currentUser();
        var results = deliberationRepository.findBySemesterIdWithStudentGroup(semesterId);
        if (actor.getRole() == Role.ROLE_ADMIN) return results;
        Long departmentId = access.headDepartment(actor).getId();
        return results.stream()
                .filter(result -> departmentId.equals(result.getStudent().getGroup().getDepartment().getId()))
                .toList();
    }

    private void requireVisible(Deliberation result) {
        User actor = access.currentUser();
        access.requireStudentScope(actor, result.getStudent());
        if (actor.getRole() == Role.ROLE_STUDENT && !isPublished(result)) {
            throw new AccessDeniedException("Les résultats de ce semestre ne sont pas encore publiés.");
        }
    }

    private boolean isPublished(Deliberation result) {
        return result.getSemester().getResultsPublishedAt() != null && result.getStatus() == DeliberationStatus.LOCKED;
    }

    private Deliberation findById(Long id) {
        return deliberationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Deliberation", id));
    }

    private List<Grade> loadGrades(Deliberation d) {
        return departmentGrades(d.getStudent(), d.getSemester());
    }

    private List<Grade> departmentGrades(Student student, Semester semester) {
        Long departmentId = student.getGroup().getDepartment().getId();
        return gradeRepository.findByStudentIdAndSemesterId(student.getId(), semester.getId()).stream()
                .filter(grade -> departmentId.equals(grade.getModule().getDepartment().getId()))
                .toList();
    }

    private Map<String, Object> buildSnapshot(Deliberation d, List<Grade> grades) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("deliberationId", d.getId());
        snapshot.put("generatedAt", new java.util.Date().toString());
        snapshot.put("student", Map.of(
                "id", d.getStudent().getId(),
                "cne", d.getStudent().getCne(),
                "name", d.getStudent().getFirstName() + " " + d.getStudent().getLastName()
        ));
        snapshot.put("semester", Map.of(
                "id", d.getSemester().getId(),
                "name", d.getSemester().getName()
        ));
        snapshot.put("average", d.getSemesterAverage());
        snapshot.put("isCompensated", d.getIsCompensated());
        snapshot.put("result", d.getResult());
        snapshot.put("status", d.getStatus());

        List<Map<String, Object>> gradeList = grades.stream().map(g -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("module", g.getModule().getCode() + " - " + g.getModule().getName());
            m.put("coefModule", g.getModule().getCoefModule());
            m.put("cc", g.getCcGrade());
            m.put("tp", g.getTpGrade());
            m.put("ef", g.getEfGrade());
            m.put("nfNormal", g.getNfNormal());
            m.put("retakeGrade", g.getRetakeGrade());
            m.put("nfFinal", g.getNfFinal());
            m.put("status", g.getStatus());
            return m;
        }).toList();
        snapshot.put("grades", gradeList);
        return snapshot;
    }

    private String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                hexString.append(String.format("%02x", b));
            }
            return hexString.toString();
        } catch (Exception e) {
            return "hash-error";
        }
    }

    private DeliberationResponse toResponse(Deliberation d, List<Grade> grades) {
        List<GradeResponse> gradeResponses = grades.stream().map(g -> GradeResponse.builder()
                .id(g.getId())
                .moduleId(g.getModule().getId())
                .moduleName(g.getModule().getName())
                .moduleCode(g.getModule().getCode())
                .ccGrade(g.getCcGrade())
                .tpGrade(g.getTpGrade())
                .efGrade(g.getEfGrade())
                .nfNormal(g.getNfNormal())
                .retakeGrade(g.getRetakeGrade())
                .nfFinal(g.getNfFinal())
                .status(g.getStatus())
                .isRetakeDone(g.getIsRetakeDone())
                .build()).toList();

        return DeliberationResponse.builder()
                .id(d.getId())
                .studentId(d.getStudent().getId())
                .studentName(d.getStudent().getFirstName() + " " + d.getStudent().getLastName())
                .studentCne(d.getStudent().getCne())
                .semesterId(d.getSemester().getId())
                .semesterName(d.getSemester().getName())
                .semesterAverage(d.getSemesterAverage())
                .isCompensated(d.getIsCompensated())
                .result(d.getResult())
                .status(d.getStatus())
                .deliberationDate(d.getDeliberationDate())
                .validatedById(d.getValidatedBy() != null ? d.getValidatedBy().getId() : null)
                .validatedByUsername(d.getValidatedBy() != null ? d.getValidatedBy().getUsername() : null)
                .createdAt(d.getCreatedAt())
                .updatedAt(d.getUpdatedAt())
                .grades(gradeResponses)
                .build();
    }

    private DeliberationPVResponse toPVResponse(DeliberationPV pv) {
        return DeliberationPVResponse.builder()
                .id(pv.getId())
                .deliberationId(pv.getDeliberation().getId())
                .generatedAt(pv.getGeneratedAt())
                .generatedByUsername(pv.getGeneratedBy() != null
                        ? pv.getGeneratedBy().getUsername() : null)
                .signatureHash(pv.getSignatureHash())
                .contentSnapshot(pv.getContentSnapshot())
                .build();
    }
}
