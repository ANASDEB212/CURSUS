package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.AddPrerequisiteRequest;
import com.est.grademanagement.dto.request.CreateModuleRequest;
import com.est.grademanagement.dto.response.ModuleResponse;
import com.est.grademanagement.dto.response.PrerequisiteResponse;
import com.est.grademanagement.entity.Department;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.entity.ModulePrerequisite;
import com.est.grademanagement.entity.Semester;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.DepartmentRepository;
import com.est.grademanagement.repository.ModulePrerequisiteRepository;
import com.est.grademanagement.repository.ModuleRepository;
import com.est.grademanagement.repository.SemesterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ModuleService {

    private final ModuleRepository moduleRepository;
    private final DepartmentRepository departmentRepository;
    private final SemesterRepository semesterRepository;
    private final ModulePrerequisiteRepository prerequisiteRepository;

    @Transactional(readOnly = true)
    public List<ModuleResponse> getAll() {
        return moduleRepository.findAll().stream().map(this::toResponse).toList();
    }

    public ModuleResponse getById(Long id) {
        return toResponse(findById(id));
    }

    @Transactional
    public ModuleResponse create(CreateModuleRequest request) {
        if (moduleRepository.existsByCode(request.getCode())) {
            throw new BusinessException("Module code already exists: " + request.getCode());
        }
        boolean hasTp = Boolean.TRUE.equals(request.getHasTp());
        BigDecimal coefTp = validateCoefficients(request, hasTp);

        Department department = departmentRepository.findById(request.getDepartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department", request.getDepartmentId()));
        Semester semester = semesterRepository.findById(request.getSemesterId())
                .orElseThrow(() -> new ResourceNotFoundException("Semester", request.getSemesterId()));

        Module module = Module.builder()
                .name(request.getName())
                .code(request.getCode())
                .coefModule(request.getCoefModule())
                .coefCc(request.getCoefCc())
                .coefTp(coefTp)
                .coefEf(request.getCoefEf())
                .hasTp(hasTp)
                .department(department)
                .semester(semester)
                .build();

        return toResponse(moduleRepository.save(module));
    }

    @Transactional
    public ModuleResponse update(Long id, CreateModuleRequest request) {
        Module module = findById(id);
        boolean hasTp = Boolean.TRUE.equals(request.getHasTp());
        BigDecimal coefTp = validateCoefficients(request, hasTp);
        module.setName(request.getName());
        module.setCoefModule(request.getCoefModule());
        module.setCoefCc(request.getCoefCc());
        module.setCoefTp(coefTp);
        module.setCoefEf(request.getCoefEf());
        module.setHasTp(hasTp);
        return toResponse(moduleRepository.save(module));
    }

    public List<PrerequisiteResponse> getPrerequisites(Long moduleId) {
        if (!moduleRepository.existsById(moduleId)) {
            throw new ResourceNotFoundException("Module", moduleId);
        }
        return prerequisiteRepository.findByModuleId(moduleId).stream()
                .map(this::toPrerequisiteResponse).toList();
    }

    @Transactional
    public PrerequisiteResponse addPrerequisite(Long moduleId, AddPrerequisiteRequest request) {
        Module module = findById(moduleId);
        Module required = findById(request.getRequiredModuleId());
        if (module.getId().equals(required.getId())) {
            throw new BusinessException("A module cannot be its own prerequisite");
        }

        ModulePrerequisite prereq = ModulePrerequisite.builder()
                .module(module)
                .requiredModule(required)
                .minGradeRequired(request.getMinGradeRequired())
                .build();

        return toPrerequisiteResponse(prerequisiteRepository.save(prereq));
    }

    Module findById(Long id) {
        return moduleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Module", id));
    }

    private PrerequisiteResponse toPrerequisiteResponse(ModulePrerequisite p) {
        return PrerequisiteResponse.builder()
                .id(p.getId())
                .moduleId(p.getModule().getId())
                .requiredModuleId(p.getRequiredModule().getId())
                .requiredModuleName(p.getRequiredModule().getName())
                .requiredModuleCode(p.getRequiredModule().getCode())
                .minGradeRequired(p.getMinGradeRequired())
                .build();
    }

    private BigDecimal validateCoefficients(CreateModuleRequest request, boolean hasTp) {
        BigDecimal coefTp = hasTp && request.getCoefTp() != null ? request.getCoefTp() : BigDecimal.ZERO;
        if (Stream.of(request.getCoefCc(), coefTp, request.getCoefEf())
                .anyMatch(coefficient -> coefficient.stripTrailingZeros().scale() > 2)) {
            throw new BusinessException("Les coefficients CC, TP et EF acceptent deux décimales maximum.");
        }
        BigDecimal sum = request.getCoefCc().add(coefTp).add(request.getCoefEf());
        if (sum.compareTo(BigDecimal.ONE) != 0) {
            String components = hasTp ? "CC + TP + EF" : "CC + EF";
            throw new BusinessException("La somme " + components + " doit être égale à 1 (actuellement "
                    + sum.stripTrailingZeros().toPlainString() + ").");
        }
        return coefTp;
    }

    private ModuleResponse toResponse(Module m) {
        return ModuleResponse.builder()
                .id(m.getId())
                .name(m.getName())
                .code(m.getCode())
                .coefModule(m.getCoefModule())
                .coefCc(m.getCoefCc())
                .coefTp(m.getCoefTp())
                .coefEf(m.getCoefEf())
                .hasTp(m.getHasTp())
                .departmentId(m.getDepartment().getId())
                .departmentName(m.getDepartment().getName())
                .semesterId(m.getSemester().getId())
                .semesterName(m.getSemester().getName())
                .build();
    }
}
