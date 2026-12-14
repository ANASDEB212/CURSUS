package com.est.grademanagement.service;

import com.est.grademanagement.dto.response.stats.DepartmentStatsResponse;
import com.est.grademanagement.dto.response.stats.ModuleStatsResponse;
import com.est.grademanagement.dto.response.stats.SemesterStatsResponse;
import com.est.grademanagement.entity.Deliberation;
import com.est.grademanagement.entity.Grade;
import com.est.grademanagement.enums.DeliberationResult;
import com.est.grademanagement.enums.DeliberationStatus;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.*;
import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatisticsService {

    private final DepartmentRepository departmentRepository;
    private final ModuleRepository moduleRepository;
    private final SemesterRepository semesterRepository;
    private final GradeRepository gradeRepository;
    private final DeliberationRepository deliberationRepository;
    private final StudentRepository studentRepository;

    // ── Department ─────────────────────────────────────────────

    public DepartmentStatsResponse getDepartmentStats(Long departmentId) {
        var department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Department", departmentId));

        List<Deliberation> deptDelibs = deliberationRepository.findByDepartmentId(departmentId);
        boolean allValidated = !deptDelibs.isEmpty() && deptDelibs.stream()
                .allMatch(d -> d.getStatus() == DeliberationStatus.VALIDATED
                            || d.getStatus() == DeliberationStatus.LOCKED);
        if (!allValidated) {
            throw new BusinessException(
                    "Les statistiques ne sont pas disponibles : toutes les délibérations de la filière doivent être validées.",
                    HttpStatus.FORBIDDEN);
        }

        List<Grade> grades = gradeRepository.findAllByDepartmentId(departmentId);
        List<Deliberation> delibs = deliberationRepository.findByDepartmentId(departmentId);

        long validated   = countResult(delibs, DeliberationResult.VALIDATED);
        long compensated = countResult(delibs, DeliberationResult.COMPENSATED);
        long failed      = countResult(delibs, DeliberationResult.FAILED);
        long total       = delibs.size();

        BigDecimal avg = averageNf(grades);

        return DepartmentStatsResponse.builder()
                .departmentId(department.getId())
                .departmentName(department.getName())
                .departmentCode(department.getCode())
                .totalStudents(studentRepository.findByDepartmentId(departmentId).size())
                .totalModules(moduleRepository.findByDepartmentId(departmentId).size())
                .overallAverageGrade(avg)
                .deliberationsTotal(total)
                .deliberationsValidated(validated)
                .deliberationsCompensated(compensated)
                .deliberationsFailed(failed)
                .successRate(total == 0 ? 0 : round100((validated + compensated) * 100.0 / total))
                .compensationRate(total == 0 ? 0 : round100(compensated * 100.0 / total))
                .failureRate(total == 0 ? 0 : round100(failed * 100.0 / total))
                .build();
    }

    // ── Module ─────────────────────────────────────────────────

    public ModuleStatsResponse getModuleStats(Long moduleId) {
        var module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Module", moduleId));

        List<Grade> grades = gradeRepository.findByModuleId(moduleId).stream()
                .filter(g -> g.getNfFinal() != null)
                .toList();

        long validated = grades.stream().filter(g -> g.getNfFinal().doubleValue() >= 10).count();
        long failed    = grades.stream().filter(g -> g.getNfFinal().doubleValue() < 4).count();
        long retake    = grades.stream()
                .filter(g -> g.getNfFinal().doubleValue() >= 4 && g.getNfFinal().doubleValue() < 10).count();
        int total = grades.size();

        return ModuleStatsResponse.builder()
                .moduleId(module.getId())
                .moduleName(module.getName())
                .moduleCode(module.getCode())
                .totalGrades(total)
                .averageCc(avgField(grades, "cc"))
                .averageTp(avgField(grades, "tp"))
                .averageEf(avgField(grades, "ef"))
                .averageNfNormal(avgField(grades, "nfNormal"))
                .averageNfFinal(avgField(grades, "nfFinal"))
                .minNfFinal(total == 0 ? null : grades.stream()
                        .map(Grade::getNfFinal).min(BigDecimal::compareTo).orElse(null))
                .maxNfFinal(total == 0 ? null : grades.stream()
                        .map(Grade::getNfFinal).max(BigDecimal::compareTo).orElse(null))
                .validated(validated)
                .retake(retake)
                .failed(failed)
                .successRate(total == 0 ? 0 : round100(validated * 100.0 / total))
                .retakeRate(total == 0 ? 0 : round100(retake  * 100.0 / total))
                .failureRate(total == 0 ? 0 : round100(failed  * 100.0 / total))
                .gradeDistribution(buildDistribution(grades))
                .build();
    }

    // ── Semester ───────────────────────────────────────────────

    public SemesterStatsResponse getSemesterStats(Long semesterId) {
        var semester = semesterRepository.findById(semesterId)
                .orElseThrow(() -> new ResourceNotFoundException("Semester", semesterId));

        List<Deliberation> delibs = deliberationRepository.findBySemesterId(semesterId);
        List<Grade> allGrades = gradeRepository.findAllBySemesterId(semesterId);

        long validated   = countResult(delibs, DeliberationResult.VALIDATED);
        long compensated = countResult(delibs, DeliberationResult.COMPENSATED);
        long failed      = countResult(delibs, DeliberationResult.FAILED);
        long total       = delibs.size();

        BigDecimal semAvg = delibs.stream()
                .filter(d -> d.getSemesterAverage() != null)
                .map(Deliberation::getSemesterAverage)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(total > 0 ? BigDecimal.valueOf(total) : BigDecimal.ONE, 2, RoundingMode.HALF_UP);

        // Per-module stats within this semester
        List<Long> moduleIds = allGrades.stream()
                .map(g -> g.getModule().getId()).distinct().toList();
        List<ModuleStatsResponse> moduleStats = moduleIds.stream()
                .map(this::getModuleStats).toList();

        return SemesterStatsResponse.builder()
                .semesterId(semester.getId())
                .semesterName(semester.getName())
                .totalStudents((int) total)
                .averageSemesterGrade(semAvg)
                .validated(validated)
                .compensated(compensated)
                .failed(failed)
                .successRate(total == 0 ? 0 : round100((validated + compensated) * 100.0 / total))
                .moduleStats(moduleStats)
                .build();
    }

    // ── Helpers ────────────────────────────────────────────────

    private BigDecimal averageNf(List<Grade> grades) {
        List<BigDecimal> finals = grades.stream()
                .filter(g -> g.getNfFinal() != null).map(Grade::getNfFinal).toList();
        if (finals.isEmpty()) return BigDecimal.ZERO;
        BigDecimal sum = finals.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(finals.size()), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal avgField(List<Grade> grades, String field) {
        OptionalDouble opt = grades.stream().mapToDouble(g -> switch (field) {
            case "cc"       -> g.getCcGrade()     != null ? g.getCcGrade().doubleValue()     : Double.NaN;
            case "tp"       -> g.getTpGrade()     != null ? g.getTpGrade().doubleValue()     : Double.NaN;
            case "ef"       -> g.getEfGrade()     != null ? g.getEfGrade().doubleValue()     : Double.NaN;
            case "nfNormal" -> g.getNfNormal()    != null ? g.getNfNormal().doubleValue()    : Double.NaN;
            case "nfFinal"  -> g.getNfFinal()     != null ? g.getNfFinal().doubleValue()     : Double.NaN;
            default -> Double.NaN;
        }).filter(d -> !Double.isNaN(d)).average();
        return opt.isPresent()
                ? BigDecimal.valueOf(opt.getAsDouble()).setScale(2, RoundingMode.HALF_UP)
                : null;
    }

    private Map<String, Long> buildDistribution(List<Grade> grades) {
        Map<String, Long> dist = new LinkedHashMap<>();
        dist.put("0-4",   grades.stream().filter(g -> g.getNfFinal().doubleValue() <  4).count());
        dist.put("4-8",   grades.stream().filter(g -> g.getNfFinal().doubleValue() >= 4  && g.getNfFinal().doubleValue() < 8).count());
        dist.put("8-10",  grades.stream().filter(g -> g.getNfFinal().doubleValue() >= 8  && g.getNfFinal().doubleValue() < 10).count());
        dist.put("10-12", grades.stream().filter(g -> g.getNfFinal().doubleValue() >= 10 && g.getNfFinal().doubleValue() < 12).count());
        dist.put("12-14", grades.stream().filter(g -> g.getNfFinal().doubleValue() >= 12 && g.getNfFinal().doubleValue() < 14).count());
        dist.put("14-16", grades.stream().filter(g -> g.getNfFinal().doubleValue() >= 14 && g.getNfFinal().doubleValue() < 16).count());
        dist.put("16-20", grades.stream().filter(g -> g.getNfFinal().doubleValue() >= 16).count());
        return dist;
    }

    private long countResult(List<Deliberation> delibs, DeliberationResult r) {
        return delibs.stream().filter(d -> r == d.getResult()).count();
    }

    private double round100(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
