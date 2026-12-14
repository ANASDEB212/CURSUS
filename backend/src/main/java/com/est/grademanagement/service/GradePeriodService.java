package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.CreateGradePeriodRequest;
import com.est.grademanagement.dto.request.ExtendGradePeriodRequest;
import com.est.grademanagement.dto.response.GradePeriodResponse;
import com.est.grademanagement.entity.Department;
import com.est.grademanagement.entity.Grade;
import com.est.grademanagement.entity.GradePeriod;
import com.est.grademanagement.entity.Semester;
import com.est.grademanagement.entity.TeacherModule;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.GradePeriodType;
import com.est.grademanagement.enums.NotificationType;
import com.est.grademanagement.enums.Role;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.enums.GradeStatus;
import com.est.grademanagement.repository.ClaimPeriodRepository;
import com.est.grademanagement.repository.DepartmentRepository;
import com.est.grademanagement.repository.GradePeriodRepository;
import com.est.grademanagement.repository.GradeRepository;
import com.est.grademanagement.repository.ModuleRepository;
import com.est.grademanagement.repository.SemesterRepository;
import com.est.grademanagement.repository.StudentRepository;
import com.est.grademanagement.repository.TeacherModuleRepository;
import com.est.grademanagement.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class GradePeriodService {

    private final GradePeriodRepository gradePeriodRepository;
    private final SemesterWorkflowService workflow;
    private final ClaimPeriodRepository claimPeriodRepository;
    private final ModuleRepository moduleRepository;
    private final TeacherModuleRepository teacherModuleRepository;
    private final GradeRepository gradeRepository;
    private final StudentRepository studentRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GradePeriodResponse create(CreateGradePeriodRequest request) {
        if (request.getOpenDate().isAfter(request.getCloseDate())) {
            throw new BusinessException("La date d'ouverture doit être avant la date de fermeture");
        }
        Semester semester = workflow.lockSemester(request.getSemesterId());
        workflow.requireBeforeDeliberation(semester);

        if (semester.getStartDate() != null && semester.getEndDate() != null) {
            if (request.getOpenDate().toLocalDate().isBefore(semester.getStartDate()) ||
                request.getCloseDate().toLocalDate().isAfter(semester.getEndDate())) {
                throw new BusinessException(
                    "La période de saisie doit être comprise dans l'intervalle du semestre ("
                    + semester.getStartDate() + " → " + semester.getEndDate() + ")");
            }
        }

        if (gradePeriodRepository.findBySemesterIdAndType(semester.getId(), request.getType()).isPresent()) {
            throw new BusinessException("Une période de type " + request.getType() + " existe déjà pour ce semestre");
        }

        if (request.getType() == GradePeriodType.RETAKE) {
            workflow.requireGradingClosed(semester.getId(), GradePeriodType.NORMAL);
            workflow.requireClaimsClosed(semester.getId(), GradePeriodType.NORMAL);
        }

        GradePeriod period = GradePeriod.builder()
                .semester(semester)
                .type(request.getType())
                .openDate(request.getOpenDate())
                .closeDate(request.getCloseDate())
                .isLocked(false)
                .build();

        GradePeriodResponse response = toResponse(gradePeriodRepository.save(period));

        // Notify all teachers assigned to modules in this semester
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        String typeLabel = request.getType() == GradePeriodType.RETAKE ? "de rattrapage" : "normale";
        String msg = String.format(
            "Une période de saisie %s est ouverte pour le semestre \"%s\" du %s au %s. Veuillez saisir les notes de vos modules.",
            typeLabel, semester.getName(),
            request.getOpenDate().format(fmt), request.getCloseDate().format(fmt)
        );

        List<Long> moduleIds = moduleRepository.findBySemesterId(semester.getId())
                .stream().map(m -> m.getId()).toList();

        if (request.getType() == GradePeriodType.RETAKE) {
            // Only notify teachers who have at least one RETAKE-status student in their module/group
            List<Grade> retakeGrades = gradeRepository.findBySemesterIdAndStatus(semester.getId(), GradeStatus.RETAKE);
            retakeGrades.stream()
                    .flatMap(g -> teacherModuleRepository
                            .findByModuleIdAndGroupId(g.getModule().getId(), g.getStudent().getGroup().getId())
                            .stream()
                            .map(tm -> tm.getTeacher().getUser()))
                    .distinct()
                    .forEach(user -> notificationService.send(user, NotificationType.GRADE_PERIOD_OPEN, msg));

            // Notify students with RETAKE status
            String studentMsg = String.format(
                "La période de rattrapage est ouverte pour le semestre \"%s\" du %s au %s. Consultez vos notes pour les modules concernés.",
                semester.getName(),
                request.getOpenDate().format(fmt), request.getCloseDate().format(fmt)
            );
            retakeGrades.stream()
                    .map(g -> g.getStudent().getUser())
                    .distinct()
                    .forEach(u -> notificationService.send(u, NotificationType.RETAKE_OPEN, studentMsg));
        } else {
            if (!moduleIds.isEmpty()) {
                teacherModuleRepository.findDistinctUsersByModuleIds(moduleIds)
                        .forEach(user -> notificationService.send(user, NotificationType.GRADE_PERIOD_OPEN, msg));
            }
        }

        return response;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long id) {
        GradePeriod period = findById(id);
        workflow.requireBeforeDeliberation(workflow.lockSemester(period.getSemester().getId()));
        if (claimPeriodRepository.findBySemesterId(period.getSemester().getId()).stream()
                .anyMatch(claimPeriod -> claimPeriod.getType() == period.getType())) {
            throw new BusinessException("Supprimez d’abord la période de réclamation correspondante.");
        }

        if (period.getType() == GradePeriodType.NORMAL) {
            boolean retakePeriodExists = gradePeriodRepository.findBySemesterId(period.getSemester().getId())
                    .stream()
                    .anyMatch(p -> p.getType() == GradePeriodType.RETAKE);
            if (retakePeriodExists) {
                throw new BusinessException(
                        "Impossible de supprimer la période de saisie normale : supprimez d'abord la période de rattrapage du semestre \""
                        + period.getSemester().getName() + "\".");
            }
        }

        if (period.getType() == GradePeriodType.RETAKE) {
            Long semesterId = period.getSemester().getId();
            List<Grade> submitted = gradeRepository
                    .findAllBySemesterId(semesterId)
                    .stream()
                    .filter(g -> Boolean.TRUE.equals(g.getIsRetakeDone()))
                    .toList();
            submitted.forEach(g -> {
                g.setRetakeGrade(null);
                g.setIsRetakeDone(false);
                g.setNfFinal(g.getNfNormal());
            });
            if (!submitted.isEmpty()) {
                gradeRepository.saveAll(submitted);
            }
        }

        gradePeriodRepository.delete(period);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GradePeriodResponse lock(Long id) {
        GradePeriod period = findById(id);
        workflow.lockSemester(period.getSemester().getId());
        if (Boolean.TRUE.equals(period.getIsLocked())) {
            throw new BusinessException("Grade period is already locked");
        }

        // Resolve lazy fields before save
        String semesterName = period.getSemester().getName();
        Long semesterId = period.getSemester().getId();
        GradePeriodType type = period.getType();

        period.setIsLocked(true);
        GradePeriodResponse response = toResponse(gradePeriodRepository.save(period));

        String typeLabel = type == GradePeriodType.RETAKE ? "de rattrapage" : "normale";
        String msg = String.format(
            "La période de saisie %s du semestre \"%s\" a été verrouillée par l'administrateur. Aucune modification de notes n'est plus possible.",
            typeLabel, semesterName
        );
        List<Long> moduleIds = moduleRepository.findBySemesterId(semesterId)
                .stream().map(m -> m.getId()).toList();
        log.info("[lock] semesterId={} moduleCount={}", semesterId, moduleIds.size());
        if (!moduleIds.isEmpty()) {
            var teachers = teacherModuleRepository.findDistinctUsersByModuleIds(moduleIds);
            log.info("[lock] teacherCount={}", teachers.size());
            teachers.forEach(u -> {
                log.info("[lock] sending GRADE_PERIOD_CLOSED to userId={}", u.getId());
                notificationService.send(u, NotificationType.GRADE_PERIOD_CLOSED, msg);
            });
        } else {
            log.warn("[lock] no modules found for semesterId={} — no notifications sent", semesterId);
        }

        if (type == GradePeriodType.RETAKE) {
            notifyMissingRetakes(semesterId, semesterName);
        } else {
            notifyGradeStatus(semesterId, type);
        }

        return response;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GradePeriodResponse unlock(Long id) {
        GradePeriod period = findById(id);
        workflow.requireBeforeDeliberation(workflow.lockSemester(period.getSemester().getId()));
        if (Boolean.FALSE.equals(period.getIsLocked())) {
            throw new BusinessException("Grade period is already unlocked");
        }
        Long semesterId = period.getSemester().getId();
        GradePeriodType type = period.getType();
        boolean claimPeriodExists = claimPeriodRepository.findBySemesterId(semesterId)
                .stream()
                .anyMatch(cp -> cp.getType() == type);
        if (claimPeriodExists) {
            String sessionLabel = type == GradePeriodType.RETAKE ? "rattrapage" : "normale";
            throw new BusinessException(
                    "Impossible de déverrouiller cette période de saisie : une période de réclamation "
                    + sessionLabel + " existe déjà pour le semestre \"" + period.getSemester().getName() + "\".");
        }
        period.setIsLocked(false);
        return toResponse(gradePeriodRepository.save(period));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GradePeriodResponse extend(Long id, ExtendGradePeriodRequest request) {
        if (request.getOpenDate().isAfter(request.getCloseDate())) {
            throw new BusinessException("La date d'ouverture doit être avant la date de fermeture");
        }
        GradePeriod period = findById(id);
        workflow.requireBeforeDeliberation(workflow.lockSemester(period.getSemester().getId()));

        // Resolve lazy fields before save
        String semesterName = period.getSemester().getName();
        Long semesterId = period.getSemester().getId();
        GradePeriodType type = period.getType();

        boolean claimPeriodExists = claimPeriodRepository.findBySemesterId(semesterId)
                .stream()
                .anyMatch(cp -> cp.getType() == type);
        if (claimPeriodExists) {
            String sessionLabel = type == GradePeriodType.RETAKE ? "rattrapage" : "normale";
            throw new BusinessException(
                    "Impossible de prolonger cette période de saisie : une période de réclamation "
                    + sessionLabel + " existe déjà pour le semestre \"" + semesterName + "\".");
        }
        if (type == GradePeriodType.NORMAL) {
            boolean retakePeriodExists = gradePeriodRepository.findBySemesterId(semesterId)
                    .stream()
                    .anyMatch(p -> p.getType() == GradePeriodType.RETAKE);
            if (retakePeriodExists) {
                throw new BusinessException(
                        "Impossible de prolonger la période de saisie normale : une période de saisie de rattrapage existe déjà pour le semestre \""
                        + semesterName + "\".");
            }
        }

        period.setOpenDate(request.getOpenDate());
        period.setCloseDate(request.getCloseDate());
        period.setIsLocked(false);
        GradePeriodResponse response = toResponse(gradePeriodRepository.save(period));

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        String typeLabel = type == GradePeriodType.RETAKE ? "de rattrapage" : "normale";
        String msg = String.format(
            "La période de saisie %s du semestre \"%s\" a été prolongée jusqu'au %s. Vous pouvez à nouveau saisir des notes.",
            typeLabel, semesterName, request.getCloseDate().format(fmt)
        );
        List<Long> moduleIds = moduleRepository.findBySemesterId(semesterId)
                .stream().map(m -> m.getId()).toList();
        if (!moduleIds.isEmpty()) {
            teacherModuleRepository.findDistinctUsersByModuleIds(moduleIds)
                    .forEach(u -> notificationService.send(u, NotificationType.GRADE_PERIOD_OPEN, msg));
        }
        return response;
    }

    @Scheduled(cron = "0 * * * * *")
    @Transactional
    public void closeExpiredPeriods() {
        LocalDateTime now = LocalDateTime.now();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

        List<GradePeriod> unlocked = gradePeriodRepository.findUnlockedWithSemester();
        List<GradePeriod> expired = unlocked.stream().filter(p -> now.isAfter(p.getCloseDate())).toList();
        if (!expired.isEmpty()) {
            log.info("[scheduler] {} période(s) expirée(s) trouvée(s) sur {}", expired.size(), unlocked.size());
        }

        expired.forEach(p -> {
            p.setIsLocked(true);
            gradePeriodRepository.save(p);
            log.info("[scheduler] auto-verrouillée: periodId={} semester={} type={}", p.getId(), p.getSemester().getName(), p.getType());

            String typeLabel = p.getType() == GradePeriodType.RETAKE ? "de rattrapage" : "normale";
            String msg = String.format(
                "La période de saisie %s du semestre \"%s\" est terminée (clôturée le %s). Aucune modification de notes n'est plus possible.",
                typeLabel, p.getSemester().getName(), p.getCloseDate().format(fmt)
            );

            List<Long> moduleIds = moduleRepository.findBySemesterId(p.getSemester().getId())
                    .stream().map(m -> m.getId()).toList();
            log.info("[scheduler] periodId={} → {} module(s)", p.getId(), moduleIds.size());
            if (!moduleIds.isEmpty()) {
                var teachers = teacherModuleRepository.findDistinctUsersByModuleIds(moduleIds);
                log.info("[scheduler] periodId={} → {} enseignant(s) à notifier", p.getId(), teachers.size());
                teachers.forEach(u -> notificationService.send(u, NotificationType.GRADE_PERIOD_CLOSED, msg));
            } else {
                log.warn("[scheduler] periodId={} — aucun module trouvé pour semesterId={}, pas de notification", p.getId(), p.getSemester().getId());
            }

            if (p.getType() == GradePeriodType.RETAKE) {
                notifyMissingRetakes(p.getSemester().getId(), p.getSemester().getName());
            } else {
                notifyGradeStatus(p.getSemester().getId(), p.getType());
            }
        });
    }

    private void notifyGradeStatus(Long semesterId, GradePeriodType type) {
        List<Long> moduleIds = moduleRepository.findBySemesterId(semesterId)
                .stream().map(m -> m.getId()).toList();
        if (moduleIds.isEmpty()) return;

        List<Object[]> pairs = teacherModuleRepository.findDistinctModuleGroupPairs(moduleIds);
        if (pairs.isEmpty()) return;

        Map<Long, Boolean>      deptComplete  = new LinkedHashMap<>();
        Map<Long, List<String>> missingByDept = new LinkedHashMap<>();
        List<String>            allMissing    = new java.util.ArrayList<>();
        Map<Long, String>       deptNames     = new LinkedHashMap<>();
        boolean allComplete = true;

        for (Object[] row : pairs) {
            Long   moduleId  = (Long)   row[0];
            Long   groupId   = (Long)   row[1];
            String modName   = (String) row[2];
            String grpName   = (String) row[3];
            Long   deptId    = (Long)   row[4];
            String deptName  = (String) row[5];

            long studentCount = studentRepository.countByGroupId(groupId);
            if (studentCount == 0) continue;

            deptNames.putIfAbsent(deptId, deptName);
            long ungradedCount = studentRepository.countStudentsWithoutGradeForModule(groupId, moduleId);

            if (ungradedCount > 0) {
                allComplete = false;
                deptComplete.put(deptId, false);
                long gradedCount = studentCount - ungradedCount;
                String info = modName + " – " + grpName + " (" + gradedCount + "/" + studentCount + " notés)";
                allMissing.add(info);
                missingByDept.computeIfAbsent(deptId, k -> new java.util.ArrayList<>()).add(info);
            } else {
                deptComplete.putIfAbsent(deptId, true);
            }
        }

        if (deptNames.isEmpty()) return;

        String session = type == GradePeriodType.RETAKE ? "Rattrapage" : "Normale";

        // ── Notes manquantes ─────────────────────────────────────────────────
        if (!allMissing.isEmpty()) {
            // Notifier les admins avec la liste globale
            String adminMsg = "Session [" + session + "] – Notes manquantes : "
                    + String.join(" | ", allMissing);
            userRepository.findByRole(Role.ROLE_ADMIN)
                    .forEach(admin -> notificationService.send(admin, NotificationType.GRADE_PERIOD_CLOSED, adminMsg));

            // Notifier chaque chef concerné avec uniquement ses modules manquants
            Set<Long> incompleteDeptIds = missingByDept.keySet();
            Map<Long, Department> deptById = departmentRepository.findAllById(incompleteDeptIds)
                    .stream().collect(Collectors.toMap(Department::getId, d -> d));
            missingByDept.forEach((deptId, items) -> {
                Department dept = deptById.get(deptId);
                if (dept != null && dept.getHeadTeacher() != null && dept.getHeadTeacher().getUser() != null) {
                    String chefMsg = "Session [" + session + "] – Notes manquantes dans votre filière \""
                            + dept.getName() + "\" : " + String.join(" | ", items);
                    notificationService.send(dept.getHeadTeacher().getUser(), NotificationType.GRADE_PERIOD_CLOSED, chefMsg);
                }
            });
        }

        // ── Tous les modules notés ────────────────────────────────────────────
        // Notifier chaque chef dont la filière est entièrement notée
        Set<Long> completeDeptIds = deptComplete.entrySet().stream()
                .filter(Map.Entry::getValue)
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());

        if (!completeDeptIds.isEmpty()) {
            Map<Long, Department> deptById = departmentRepository.findAllById(completeDeptIds)
                    .stream().collect(Collectors.toMap(Department::getId, d -> d));
            completeDeptIds.forEach(deptId -> {
                Department dept = deptById.get(deptId);
                if (dept != null && dept.getHeadTeacher() != null && dept.getHeadTeacher().getUser() != null) {
                    String msg = "Session [" + session + "] – Tous les modules de votre filière \""
                            + dept.getName() + "\" ont été entièrement notés.";
                    notificationService.send(dept.getHeadTeacher().getUser(), NotificationType.GRADE_PERIOD_CLOSED, msg);
                }
            });
        }

        // Notifier les admins si TOUTES les filières sont complètes
        if (allComplete) {
            String adminMsg = "Session [" + session + "] – Tous les modules de toutes les filières ont été entièrement notés.";
            userRepository.findByRole(Role.ROLE_ADMIN)
                    .forEach(admin -> notificationService.send(admin, NotificationType.GRADE_PERIOD_CLOSED, adminMsg));
        }
    }

    private void notifyMissingRetakes(Long semesterId, String semesterName) {
        // All grades eligible for retake (status = RETAKE)
        List<Grade> retakeGrades = gradeRepository.findBySemesterIdAndStatus(semesterId, GradeStatus.RETAKE);
        if (retakeGrades.isEmpty()) return;

        List<Grade> missingRetakes = retakeGrades.stream()
                .filter(g -> !Boolean.TRUE.equals(g.getIsRetakeDone()))
                .toList();

        // Departments that have at least one retake-eligible student
        Set<Long> allRetakeDeptIds = retakeGrades.stream()
                .map(g -> g.getModule().getDepartment().getId())
                .collect(Collectors.toSet());

        Map<Long, List<String>> missingByDept = new LinkedHashMap<>();
        Map<User, List<String>> missingByTeacher = new LinkedHashMap<>();
        List<String> allItems = new java.util.ArrayList<>();

        for (Grade grade : missingRetakes) {
            String studentName = grade.getStudent().getFirstName()
                    + " " + grade.getStudent().getLastName();
            String moduleName  = grade.getModule().getName();
            Long   groupId     = grade.getStudent().getGroup().getId();
            Long   moduleId    = grade.getModule().getId();
            Long   deptId      = grade.getModule().getDepartment().getId();
            String deptName    = grade.getModule().getDepartment().getName();

            List<TeacherModule> tms = teacherModuleRepository.findByModuleIdAndGroupId(moduleId, groupId);
            String teacherName;
            User   teacherUser;
            if (tms.isEmpty()) {
                teacherName = "Non affecté";
                teacherUser = null;
            } else {
                teacherName = tms.get(0).getTeacher().getFirstName()
                        + " " + tms.get(0).getTeacher().getLastName();
                teacherUser = tms.get(0).getTeacher().getUser();
            }

            allItems.add(String.format("Enseignant : %s | Étudiant : %s | Module : %s | Filière : %s",
                    teacherName, studentName, moduleName, deptName));
            missingByDept.computeIfAbsent(deptId, k -> new java.util.ArrayList<>())
                    .add(String.format("Module : %s | Étudiant : %s | Enseignant : %s",
                            moduleName, studentName, teacherName));
            if (teacherUser != null) {
                missingByTeacher.computeIfAbsent(teacherUser, k -> new java.util.ArrayList<>())
                        .add(String.format("Étudiant : %s | Module : %s", studentName, moduleName));
            }
        }

        // Departments fully graded = have retake students but none missing
        Set<Long> completeDeptIds = allRetakeDeptIds.stream()
                .filter(id -> !missingByDept.containsKey(id))
                .collect(Collectors.toSet());

        List<User> admins = userRepository.findByRole(Role.ROLE_ADMIN);

        if (!allItems.isEmpty()) {
            String adminMsg = "Rattrapage [" + semesterName + "] – "
                    + allItems.size() + " note(s) non saisie(s) : "
                    + String.join(" || ", allItems);
            admins.forEach(a -> notificationService.send(a, NotificationType.GRADE_PERIOD_CLOSED, adminMsg));
        } else {
            String adminOkMsg = "Rattrapage [" + semesterName + "] – Tous les rattrapages ont été saisis.";
            admins.forEach(a -> notificationService.send(a, NotificationType.GRADE_PERIOD_CLOSED, adminOkMsg));
        }

        Set<Long> allChefDeptIds = Stream.concat(missingByDept.keySet().stream(), completeDeptIds.stream())
                .collect(Collectors.toSet());
        Map<Long, Department> deptById = departmentRepository.findAllById(allChefDeptIds)
                .stream().collect(Collectors.toMap(Department::getId, d -> d));

        missingByDept.forEach((deptId, items) -> {
            Department dept = deptById.get(deptId);
            if (dept != null && dept.getHeadTeacher() != null && dept.getHeadTeacher().getUser() != null) {
                String chefMsg = "Rattrapage [" + semesterName
                        + "] – Notes non saisies dans votre filière \""
                        + dept.getName() + "\" : " + String.join(" || ", items);
                notificationService.send(dept.getHeadTeacher().getUser(),
                        NotificationType.GRADE_PERIOD_CLOSED, chefMsg);
            }
        });

        completeDeptIds.forEach(deptId -> {
            Department dept = deptById.get(deptId);
            if (dept != null && dept.getHeadTeacher() != null && dept.getHeadTeacher().getUser() != null) {
                String chefOkMsg = "Rattrapage [" + semesterName
                        + "] – Tous les rattrapages de votre filière \""
                        + dept.getName() + "\" ont été saisis.";
                notificationService.send(dept.getHeadTeacher().getUser(),
                        NotificationType.GRADE_PERIOD_CLOSED, chefOkMsg);
            }
        });

        // ── Enseignants avec rattrapages non saisis ───────────────────────────
        missingByTeacher.forEach((teacherUser, items) -> {
            String teacherMsg = "Rattrapage [" + semesterName + "] – Vous n'avez pas saisi "
                    + items.size() + " note(s) de rattrapage : "
                    + String.join(" || ", items);
            notificationService.send(teacherUser, NotificationType.GRADE_PERIOD_CLOSED, teacherMsg);
        });
    }

    public boolean hasClosedPeriod() {
        return gradePeriodRepository.existsByIsLockedTrue();
    }

    public Map<String, Object> debugNotifications(Long id) {
        GradePeriod period = findById(id);
        Long semesterId = period.getSemester().getId();
        String semesterName = period.getSemester().getName();

        List<Long> moduleIds = moduleRepository.findBySemesterId(semesterId)
                .stream().map(m -> m.getId()).toList();

        List<User> teachers = moduleIds.isEmpty()
                ? List.of()
                : teacherModuleRepository.findDistinctUsersByModuleIds(moduleIds);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("periodId", id);
        result.put("isLocked", period.getIsLocked());
        result.put("closeDate", period.getCloseDate());
        result.put("semesterId", semesterId);
        result.put("semesterName", semesterName);
        result.put("moduleCount", moduleIds.size());
        result.put("moduleIds", moduleIds);
        result.put("teacherCount", teachers.size());
        result.put("teacherIds", teachers.stream().map(u -> u.getId()).toList());
        result.put("teacherUsernames", teachers.stream().map(u -> u.getUsername()).toList());
        result.put("diagnostic", moduleIds.isEmpty()
                ? "PROBLEME: Aucun module rattaché à ce semestre → pas de notification possible"
                : teachers.isEmpty()
                    ? "PROBLEME: Modules trouvés mais aucun enseignant affecté → pas de notification possible"
                    : "OK: " + teachers.size() + " enseignant(s) seront notifiés");
        return result;
    }

    public List<GradePeriodResponse> getAll() {
        return gradePeriodRepository.findAll().stream()
                .map(this::toResponse).toList();
    }

    public List<GradePeriodResponse> getActive() {
        return gradePeriodRepository.findActiveWithSemester(LocalDateTime.now()).stream()
                .map(this::toResponse).toList();
    }

    public GradePeriodResponse getById(Long id) {
        return toResponse(findById(id));
    }

    private GradePeriod findById(Long id) {
        return gradePeriodRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("GradePeriod", id));
    }

    private GradePeriodResponse toResponse(GradePeriod p) {
        return GradePeriodResponse.builder()
                .id(p.getId())
                .semesterId(p.getSemester().getId())
                .semesterName(p.getSemester().getName())
                .type(p.getType())
                .openDate(p.getOpenDate())
                .closeDate(p.getCloseDate())
                .isLocked(p.getIsLocked())
                .createdAt(p.getCreatedAt())
                .build();
    }
}
