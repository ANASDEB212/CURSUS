package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.AssignTeacherModuleRequest;
import com.est.grademanagement.dto.request.UpdateTeacherModuleRequest;
import com.est.grademanagement.dto.response.TeacherModuleResponse;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.entity.StudentGroup;
import com.est.grademanagement.entity.Teacher;
import com.est.grademanagement.entity.TeacherModule;
import com.est.grademanagement.entity.TeacherModuleId;
import com.est.grademanagement.enums.NotificationType;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TeacherModuleService {

    private final TeacherModuleRepository teacherModuleRepository;
    private final TeacherRepository teacherRepository;
    private final ModuleRepository moduleRepository;
    private final StudentGroupRepository groupRepository;
    private final NotificationService notificationService;

    public List<TeacherModuleResponse> getAll() {
        return teacherModuleRepository.findAll().stream()
                .map(this::toResponse).toList();
    }

    public List<TeacherModuleResponse> getByTeacher(Long teacherId) {
        if (!teacherRepository.existsById(teacherId)) {
            throw new ResourceNotFoundException("Teacher", teacherId);
        }
        return teacherModuleRepository.findByTeacherId(teacherId).stream()
                .map(this::toResponse).toList();
    }

    @Transactional
    public TeacherModuleResponse assign(AssignTeacherModuleRequest request) {
        Teacher teacher = teacherRepository.findById(request.getTeacherId())
                .orElseThrow(() -> new ResourceNotFoundException("Teacher", request.getTeacherId()));
        Module module = moduleRepository.findById(request.getModuleId())
                .orElseThrow(() -> new ResourceNotFoundException("Module", request.getModuleId()));
        StudentGroup group = groupRepository.findById(request.getGroupId())
                .orElseThrow(() -> new ResourceNotFoundException("Group", request.getGroupId()));

        TeacherModuleId id = new TeacherModuleId(teacher.getId(), module.getId(), group.getId());
        if (teacherModuleRepository.existsById(id)) {
            throw new BusinessException("Cette affectation existe déjà");
        }
        if (teacherModuleRepository.existsByModuleIdAndGroupId(module.getId(), group.getId())) {
            throw new BusinessException(
                "Le module \"" + module.getName() + "\" (" + module.getCode() + ")" +
                " est déjà affecté à un autre enseignant pour le groupe " + group.getName() + ".");
        }

        TeacherModule tm = TeacherModule.builder()
                .teacher(teacher)
                .module(module)
                .group(group)
                .build();

        TeacherModuleResponse response = toResponse(teacherModuleRepository.save(tm));

        String msg = "Vous avez été affecté au module \"" + module.getName()
                + "\" (" + module.getCode() + ") — groupe " + group.getName() + ".";
        notificationService.send(teacher.getUser(), NotificationType.MODULE_ASSIGNED, msg);

        return response;
    }

    @Transactional
    public TeacherModuleResponse update(UpdateTeacherModuleRequest request) {
        unassign(request.getTeacherId(), request.getOldModuleId(), request.getOldGroupId());
        AssignTeacherModuleRequest newAssign = new AssignTeacherModuleRequest();
        newAssign.setTeacherId(request.getTeacherId());
        newAssign.setModuleId(request.getNewModuleId());
        newAssign.setGroupId(request.getNewGroupId());
        return assign(newAssign);
    }

    @Transactional
    public void unassign(Long teacherId, Long moduleId, Long groupId) {
        TeacherModuleId id = new TeacherModuleId(teacherId, moduleId, groupId);
        TeacherModule tm = teacherModuleRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Affectation introuvable"));

        Teacher teacher = tm.getTeacher();
        Module module = tm.getModule();
        StudentGroup group = tm.getGroup();

        teacherModuleRepository.delete(tm);

        String msg = "Vous avez été désaffecté du module \"" + module.getName()
                + "\" (" + module.getCode() + ") — groupe " + group.getName() + ".";
        notificationService.send(teacher.getUser(), NotificationType.MODULE_UNASSIGNED, msg);
    }

    private TeacherModuleResponse toResponse(TeacherModule tm) {
        return TeacherModuleResponse.builder()
                .teacherId(tm.getTeacher().getId())
                .teacherFirstName(tm.getTeacher().getFirstName())
                .teacherLastName(tm.getTeacher().getLastName())
                .moduleId(tm.getModule().getId())
                .moduleName(tm.getModule().getName())
                .moduleCode(tm.getModule().getCode())
                .groupId(tm.getGroup().getId())
                .groupName(tm.getGroup().getName())
                .build();
    }
}
