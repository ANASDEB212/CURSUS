package com.est.grademanagement.service;

import com.est.grademanagement.dto.response.GradeResponse;
import com.est.grademanagement.dto.response.TranscriptResponse;
import com.est.grademanagement.entity.Deliberation;
import com.est.grademanagement.entity.Grade;
import com.est.grademanagement.entity.Semester;
import com.est.grademanagement.entity.Student;
import com.est.grademanagement.enums.DeliberationStatus;
import com.est.grademanagement.enums.Role;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.DeliberationRepository;
import com.est.grademanagement.repository.GradeRepository;
import com.est.grademanagement.repository.SemesterRepository;
import com.est.grademanagement.repository.StudentRepository;
import com.est.grademanagement.util.PdfGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TranscriptService {

    private final StudentRepository studentRepository;
    private final SemesterRepository semesterRepository;
    private final GradeRepository gradeRepository;
    private final DeliberationRepository deliberationRepository;
    private final PdfGenerator pdfGenerator;
    private final AcademicResultAccess access;

    public TranscriptResponse getTranscript(Long studentId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student", studentId));
        var actor = access.currentUser();
        access.requireStudentScope(actor, student);

        // All grades → collect unique semester IDs
        List<Grade> allGrades = gradeRepository.findByStudentId(studentId);
        List<Long> semesterIds = allGrades.stream()
                .map(g -> g.getModule().getSemester().getId())
                .distinct().toList();

        List<TranscriptResponse.SemesterTranscript> semesterTranscripts = new ArrayList<>();
        BigDecimal cumulativeWeightedSum = BigDecimal.ZERO;
        BigDecimal cumulativeTotalCoef   = BigDecimal.ZERO;

        for (Long semId : semesterIds) {
            Semester semester = semesterRepository.findById(semId).orElseThrow();
            if (actor.getRole() == Role.ROLE_STUDENT && semester.getResultsPublishedAt() == null) continue;
            List<Grade> semGrades = allGrades.stream()
                    .filter(grade -> grade.getModule().getSemester().getId().equals(semId))
                    .filter(grade -> student.getGroup() == null ||
                            grade.getModule().getDepartment().getId().equals(student.getGroup().getDepartment().getId()))
                    .toList();
            if (semGrades.isEmpty()) continue;

            Optional<Deliberation> delib = deliberationRepository
                    .findByStudentIdAndSemesterId(studentId, semId);
            if (actor.getRole() == Role.ROLE_STUDENT &&
                    delib.filter(result -> result.getStatus() == DeliberationStatus.LOCKED).isEmpty()) {
                continue;
            }

            BigDecimal semAvg = delib.map(Deliberation::getSemesterAverage).orElse(null);
            String result     = delib.map(d -> d.getResult() != null ? d.getResult().name() : "PENDING")
                                     .orElse("PENDING");
            String deliberationStatus = delib.map(d -> d.getStatus().name()).orElse("PENDING");
            Boolean isComp    = delib.map(Deliberation::getIsCompensated).orElse(false);

            // Contribute to cumulative average via module coefs
            for (Grade g : semGrades) {
                if (g.getNfFinal() != null) {
                    BigDecimal coef = g.getModule().getCoefModule();
                    cumulativeWeightedSum = cumulativeWeightedSum.add(g.getNfFinal().multiply(coef));
                    cumulativeTotalCoef   = cumulativeTotalCoef.add(coef);
                }
            }

            List<GradeResponse> gradeResponses = semGrades.stream()
                    .map(this::toGradeResponse).toList();

            semesterTranscripts.add(TranscriptResponse.SemesterTranscript.builder()
                    .semesterId(semId)
                    .semesterName(semester.getName())
                    .semesterNumber(semester.getNumber())
                    .semesterAverage(semAvg)
                    .result(result)
                    .deliberationStatus(deliberationStatus)
                    .isCompensated(isComp)
                    .grades(gradeResponses)
                    .build());
        }

        // Sort by semester number
        semesterTranscripts.sort(Comparator.comparing(TranscriptResponse.SemesterTranscript::getSemesterNumber));

        BigDecimal cumulative = cumulativeTotalCoef.compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO
                : cumulativeWeightedSum.divide(cumulativeTotalCoef, 2, RoundingMode.HALF_UP);

        return TranscriptResponse.builder()
                .studentId(student.getId())
                .studentCne(student.getCne())
                .firstName(student.getFirstName())
                .lastName(student.getLastName())
                .birthDate(student.getBirthDate())
                .groupName(student.getGroup() != null ? student.getGroup().getName() : null)
                .departmentName(student.getGroup() != null
                        ? student.getGroup().getDepartment().getName() : null)
                .academicYearLabel(student.getAcademicYear() != null
                        ? student.getAcademicYear().getLabel() : null)
                .cumulativeAverage(cumulative)
                .semesters(semesterTranscripts)
                .build();
    }

    public byte[] generateTranscriptPdf(Long studentId) {
        TranscriptResponse transcript = getTranscript(studentId);
        if (transcript.getSemesters().isEmpty()) {
            throw new BusinessException("Aucun relevé de notes n’est disponible.");
        }
        return pdfGenerator.generateTranscript(transcript);
    }

    public byte[] generateTranscriptPdfForSemester(Long studentId, Long semesterId) {
        TranscriptResponse full = getTranscript(studentId);
        List<TranscriptResponse.SemesterTranscript> filtered = full.getSemesters().stream()
                .filter(s -> s.getSemesterId().equals(semesterId))
                .toList();
        if (filtered.isEmpty()) {
            throw new BusinessException("Le relevé de ce semestre n’est pas disponible.");
        }
        Deliberation delib = deliberationRepository.findByStudentIdAndSemesterId(studentId, semesterId)
                .orElseThrow(() -> new BusinessException(
                        "Le relevé n'est pas disponible : aucune délibération n'a été effectuée pour ce semestre."));
        if (delib.getStatus() != DeliberationStatus.VALIDATED && delib.getStatus() != DeliberationStatus.LOCKED) {
            throw new BusinessException(
                    "Le relevé n'est pas disponible : la délibération n'est pas encore validée pour ce semestre.");
        }

        TranscriptResponse semOnly = TranscriptResponse.builder()
                .studentId(full.getStudentId())
                .studentCne(full.getStudentCne())
                .firstName(full.getFirstName())
                .lastName(full.getLastName())
                .birthDate(full.getBirthDate())
                .groupName(full.getGroupName())
                .departmentName(full.getDepartmentName())
                .academicYearLabel(full.getAcademicYearLabel())
                .cumulativeAverage(full.getCumulativeAverage())
                .semesters(filtered)
                .build();
        return pdfGenerator.generateTranscript(semOnly);
    }

    private GradeResponse toGradeResponse(Grade g) {
        return GradeResponse.builder()
                .id(g.getId())
                .moduleId(g.getModule().getId())
                .moduleName(g.getModule().getName())
                .moduleCode(g.getModule().getCode())
                .ccGrade(g.getCcGrade()).tpGrade(g.getTpGrade()).efGrade(g.getEfGrade())
                .nfNormal(g.getNfNormal()).retakeGrade(g.getRetakeGrade()).nfFinal(g.getNfFinal())
                .status(g.getStatus()).isRetakeDone(g.getIsRetakeDone())
                .build();
    }
}
