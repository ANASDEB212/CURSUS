package com.est.grademanagement.service;

import com.est.grademanagement.dto.response.GradeResponse;
import com.est.grademanagement.dto.response.ImportResultResponse;
import com.est.grademanagement.entity.*;
import com.est.grademanagement.entity.Department;
import com.est.grademanagement.enums.AuditAction;
import com.est.grademanagement.enums.GradePeriodType;
import com.est.grademanagement.enums.NotificationType;
import com.est.grademanagement.enums.Role;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.GradePeriodClosedException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.*;
import com.est.grademanagement.util.ExcelExporter;
import com.est.grademanagement.util.ExcelParser;
import com.est.grademanagement.util.ExcelParser.GradeRow;
import com.est.grademanagement.util.ExcelParser.RetakeRow;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class GradeImportService {

    private final ExcelParser excelParser;
    private final ExcelExporter excelExporter;
    private final ModuleRepository moduleRepository;
    private final StudentGroupRepository groupRepository;
    private final StudentRepository studentRepository;
    private final GradeRepository gradeRepository;
    private final GradePeriodRepository gradePeriodRepository;
    private final TeacherRepository teacherRepository;
    private final ImportLogRepository importLogRepository;
    private final GradeCalculationService calculationService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final UserRepository userRepository;
    private final TeacherModuleRepository teacherModuleRepository;
    private final SemesterWorkflowService workflow;
    private final GradeService gradeService;

    // ─────────────────────────────────────────────
    // IMPORT
    // ─────────────────────────────────────────────

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ImportResultResponse importGrades(MultipartFile file, Long moduleId, Long groupId,
                                             String teacherUsername) {
        User performer = requireExcelAccess(teacherUsername, moduleId, groupId);
        com.est.grademanagement.entity.Module module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Module", moduleId));
        StudentGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group", groupId));
        workflow.requireBeforeDeliberation(workflow.lockSemester(module.getSemester().getId()));

        // Block import if grades already exist for this module+group
        if (gradeRepository.existsByModuleIdAndGroupId(moduleId, groupId)) {
            throw new BusinessException(
                    "Des notes existent déjà pour le module \"" + module.getName()
                    + "\" (" + module.getCode() + ") dans le groupe " + group.getName()
                    + ". Utilisez la modification individuelle pour corriger une note existante.");
        }

        // Verify grade period is open
        gradePeriodRepository.findOpenPeriod(module.getSemester().getId(), GradePeriodType.NORMAL, LocalDateTime.now())
                .orElseThrow(() -> new GradePeriodClosedException(
                        "La période de saisie [NORMAL] est fermée pour ce semestre"));

        List<GradeRow> rows;
        try {
            rows = excelParser.parse(file, Boolean.TRUE.equals(module.getHasTp()));
        } catch (Exception e) {
            return ImportResultResponse.empty("Failed to parse Excel file: " + e.getMessage());
        }

        if (rows.isEmpty()) {
            return ImportResultResponse.empty("Excel file contains no data rows");
        }

        // Validate rows against students in the group
        List<Student> groupStudents = studentRepository.findByGroupId(groupId);
        List<String> allErrors = new ArrayList<>();
        List<GradeRow> validRows = new ArrayList<>();

        for (GradeRow row : rows) {
            List<String> rowErrors = new ArrayList<>(row.errors());

            // Validate CNE exists
            Optional<Student> studentOpt = studentRepository.findByCne(row.cne());
            if (studentOpt.isEmpty()) {
                rowErrors.add("Row " + row.rowNumber() + ": CNE '" + row.cne() + "' not found");
            } else {
                Student student = studentOpt.get();
                // Validate student belongs to this group
                boolean inGroup = groupStudents.stream()
                        .anyMatch(s -> s.getId().equals(student.getId()));
                if (!inGroup) {
                    rowErrors.add("Row " + row.rowNumber() + ": Student " + row.cne()
                            + " does not belong to group " + group.getName());
                }
            }

            if (rowErrors.isEmpty()) {
                validRows.add(row);
            } else {
                allErrors.addAll(rowErrors);
            }
        }

        // Import valid rows
        List<GradeResponse> importedGrades = new ArrayList<>();
        for (GradeRow row : validRows) {
            try {
                Student student = studentRepository.findByCne(row.cne()).orElseThrow();

                calculationService.validateGradeRange(row.ccGrade(), "CC");
                calculationService.validateGradeRange(row.tpGrade(), "TP");
                calculationService.validateGradeRange(row.efGrade(), "EF");

                Grade grade = gradeRepository.findByStudentIdAndModuleId(student.getId(), moduleId)
                        .orElse(Grade.builder().student(student).module(module).build());

                boolean isNew = grade.getId() == null;
                Map<String, Object> oldSnapshot = isNew ? null : Map.of(
                        "cc", grade.getCcGrade() != null ? grade.getCcGrade() : "null",
                        "tp", grade.getTpGrade() != null ? grade.getTpGrade() : "null",
                        "ef", grade.getEfGrade() != null ? grade.getEfGrade() : "null",
                        "nf", grade.getNfNormal() != null ? grade.getNfNormal() : "null"
                );

                grade.setCcGrade(row.ccGrade());
                grade.setTpGrade(row.tpGrade());
                grade.setEfGrade(row.efGrade());

                var nfNormal = calculationService.calculateNFNormal(
                        row.ccGrade(), row.tpGrade(), row.efGrade(), module);
                grade.setNfNormal(nfNormal);
                grade.setNfFinal(nfNormal);
                grade.setStatus(calculationService.determineStatus(nfNormal));

                Grade saved = gradeRepository.save(grade);

                notificationService.send(student.getUser(), NotificationType.GRADE_ADDED,
                        "Vos notes pour " + module.getName() + " ont été importées. NF: " + nfNormal);

                auditLogService.log("Grade", saved.getId(), isNew ? AuditAction.CREATE : AuditAction.UPDATE,
                        oldSnapshot,
                        Map.of("cc", row.ccGrade() != null ? row.ccGrade() : "null",
                               "tp", row.tpGrade() != null ? row.tpGrade() : "null",
                               "ef", row.efGrade() != null ? row.efGrade() : "null",
                               "nf", nfNormal != null ? nfNormal : "null"),
                        performer, null);

                importedGrades.add(toGradeResponse(saved));
            } catch (Exception e) {
                allErrors.add("Row " + row.rowNumber() + ": Import failed — " + e.getMessage());
            }
        }

        // Notify admins and chef de filière once after successful import
        if (!importedGrades.isEmpty()) {
            String notifMsg = "L'enseignant " + teacherUsername + " a importé " + importedGrades.size()
                    + " note(s) pour le module \"" + module.getName() + "\" (" + module.getCode()
                    + ") – Groupe " + group.getName();

            userRepository.findByRole(Role.ROLE_ADMIN).forEach(admin ->
                    notificationService.send(admin, NotificationType.GRADE_IMPORT, notifMsg));

            Department dept = module.getDepartment();
            if (dept != null && dept.getHeadTeacher() != null) {
                User headUser = dept.getHeadTeacher().getUser();
                if (!headUser.getUsername().equals(teacherUsername)) {
                    notificationService.send(headUser, NotificationType.GRADE_IMPORT, notifMsg);
                }
            }
        }

        // Save import log
        saveImportLog(teacherUsername, module, group, file.getOriginalFilename(),
                rows.size(), importedGrades.size(), rows.size() - importedGrades.size(), allErrors);

        return ImportResultResponse.builder()
                .totalRows(rows.size())
                .importedRows(importedGrades.size())
                .errorRows(rows.size() - importedGrades.size())
                .errors(allErrors)
                .importedGrades(importedGrades)
                .build();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ImportResultResponse importRetakes(MultipartFile file, Long moduleId, Long groupId, String username) {
        User performer = gradeService.requireRetakeAssignment(username, moduleId, groupId);
        var module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Module", moduleId));
        StudentGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group", groupId));

        List<RetakeRow> rows;
        try {
            rows = excelParser.parseRetakes(file);
        } catch (IOException | RuntimeException e) {
            return ImportResultResponse.empty("Impossible de lire le fichier de rattrapage : " + e.getMessage());
        }

        gradeService.checkGradePeriodOpen(module.getSemester().getId(), GradePeriodType.RETAKE);
        if (rows.isEmpty()) return ImportResultResponse.empty("Aucune note de rattrapage à importer.");

        Map<String, Grade> pending = new HashMap<>();
        for (Grade grade : pendingRetakes(moduleId, groupId)) {
            pending.put(grade.getStudent().getCne().toUpperCase(Locale.ROOT), grade);
        }

        List<String> errors = new ArrayList<>();
        List<GradeResponse> imported = new ArrayList<>();
        for (RetakeRow row : rows) {
            if (!row.errors().isEmpty()) {
                errors.addAll(row.errors());
                continue;
            }
            Grade grade = pending.remove(row.cne().toUpperCase(Locale.ROOT));
            if (grade == null) {
                errors.add("Ligne " + row.rowNumber() + " : aucune note de rattrapage à saisir pour le CNE "
                        + row.cne() + " dans ce module et ce groupe.");
                continue;
            }
            imported.add(gradeService.saveRetake(grade, row.grade(), performer));
        }

        int errorCount = rows.size() - imported.size();
        saveImportLog(username, module, group, file.getOriginalFilename(), rows.size(), imported.size(), errorCount, errors);
        return ImportResultResponse.builder()
                .totalRows(rows.size()).importedRows(imported.size()).errorRows(errorCount)
                .errors(errors).importedGrades(imported).build();
    }

    @Transactional(readOnly = true)
    public byte[] generateRetakeTemplate(Long moduleId, Long groupId, String username) {
        gradeService.requireRetakeAssignment(username, moduleId, groupId);
        var module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Module", moduleId));
        List<Student> students = pendingRetakes(moduleId, groupId).stream().map(Grade::getStudent).toList();
        try {
            return excelExporter.generateRetakeTemplate(module, students);
        } catch (IOException e) {
            throw new BusinessException("Impossible de générer le modèle de rattrapage.");
        }
    }

    private List<Grade> pendingRetakes(Long moduleId, Long groupId) {
        return gradeRepository.findByModuleIdAndGroupId(moduleId, groupId).stream()
                .filter(calculationService::isRetakePending)
                .toList();
    }

    public byte[] generateTemplate(Long moduleId, Long groupId, String username) {
        requireExcelAccess(username, moduleId, groupId);
        com.est.grademanagement.entity.Module module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Module", moduleId));
        List<Student> students = studentRepository.findByGroupId(groupId);

        try {
            return excelExporter.generateGradeTemplate(module, students);
        } catch (Exception e) {
            throw new BusinessException("Failed to generate template: " + e.getMessage());
        }
    }

    // ─────────────────────────────────────────────
    // HELPERS
    // ─────────────────────────────────────────────

    private User requireExcelAccess(String username, Long moduleId, Long groupId) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new AccessDeniedException("Compte introuvable."));
        if (user.getRole() != Role.ROLE_TEACHER && user.getRole() != Role.ROLE_HEAD_OF_DEPARTMENT) {
            throw new AccessDeniedException("L’import et le modèle de notes sont réservés aux enseignants.");
        }
        if (user.getRole() == Role.ROLE_HEAD_OF_DEPARTMENT
                && !teacherModuleRepository.existsByTeacherUserIdAndModuleIdAndGroupId(
                        user.getId(), moduleId, groupId)) {
            throw new AccessDeniedException("Ce module n’est pas affecté à votre compte pour ce groupe.");
        }
        return user;
    }

    private void saveImportLog(String teacherUsername, com.est.grademanagement.entity.Module module, StudentGroup group,
                               String filename, int total, int imported, int errors,
                               List<String> errorList) {
        try {
            teacherRepository.findAll().stream()
                    .filter(t -> t.getUser().getUsername().equals(teacherUsername))
                    .findFirst()
                    .ifPresent(teacher -> {
                        com.fasterxml.jackson.databind.ObjectMapper mapper =
                                new com.fasterxml.jackson.databind.ObjectMapper();
                        String errorsJson;
                        try { errorsJson = mapper.writeValueAsString(errorList); }
                        catch (Exception e) { errorsJson = "[]"; }

                        importLogRepository.save(ImportLog.builder()
                                .teacher(teacher).module(module).group(group)
                                .filename(filename != null ? filename : "import.xlsx")
                                .totalRows(total).importedRows(imported).errorRows(errors)
                                .errors(errorsJson)
                                .build());
                    });
        } catch (Exception e) {
            log.warn("Failed to save import log: {}", e.getMessage());
        }
    }

    private GradeResponse toGradeResponse(Grade g) {
        return GradeResponse.builder()
                .id(g.getId())
                .studentId(g.getStudent().getId())
                .studentName(g.getStudent().getFirstName() + " " + g.getStudent().getLastName())
                .studentCne(g.getStudent().getCne())
                .moduleId(g.getModule().getId())
                .moduleName(g.getModule().getName())
                .moduleCode(g.getModule().getCode())
                .ccGrade(g.getCcGrade()).tpGrade(g.getTpGrade()).efGrade(g.getEfGrade())
                .nfNormal(g.getNfNormal()).nfFinal(g.getNfFinal())
                .status(g.getStatus()).isRetakeDone(g.getIsRetakeDone())
                .build();
    }
}
