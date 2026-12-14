package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.AssignDepartmentHeadRequest;
import com.est.grademanagement.dto.request.CreateDepartmentRequest;
import com.est.grademanagement.dto.response.DepartmentResponse;
import com.est.grademanagement.dto.response.DepartmentSummaryResponse;
import com.est.grademanagement.entity.AcademicYear;
import com.est.grademanagement.entity.Department;
import com.est.grademanagement.entity.Teacher;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.NotificationType;
import com.est.grademanagement.enums.Role;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.AcademicYearRepository;
import com.est.grademanagement.repository.DepartmentRepository;
import com.est.grademanagement.repository.StudentGroupRepository;
import com.est.grademanagement.repository.StudentRepository;
import com.est.grademanagement.repository.TeacherRepository;
import com.est.grademanagement.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final TeacherRepository teacherRepository;
    private final AcademicYearRepository academicYearRepository;
    private final UserRepository userRepository;
    private final StudentGroupRepository studentGroupRepository;
    private final StudentRepository studentRepository;
    private final NotificationService notificationService;
    @Lazy private final GroupService groupService;

    @Transactional(readOnly = true)
    public List<DepartmentResponse> getAll() {
        return departmentRepository.findAll().stream().map(this::toResponse).toList();
    }

    public DepartmentResponse getById(Long id) {
        return toResponse(findById(id));
    }

    public DepartmentResponse getMyDepartment(String username) {
        var user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
        var teacher = teacherRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No teacher linked to user: " + username));
        return toResponse(departmentRepository.findByHeadTeacherId(teacher.getId())
                .orElseThrow(() -> new BusinessException("Aucune filière assignée à ce chef de filière")));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DepartmentResponse create(CreateDepartmentRequest request) {
        if (departmentRepository.existsByCode(request.getCode())) {
            throw new BusinessException("Department code already exists: " + request.getCode());
        }

        AcademicYear academicYear = academicYearRepository.findById(request.getAcademicYearId())
                .orElseThrow(() -> new ResourceNotFoundException("AcademicYear", request.getAcademicYearId()));

        Department department = Department.builder()
                .name(request.getName())
                .code(request.getCode())
                .academicYear(academicYear)
                .build();
        changeHeadTeacher(department, request.getHeadTeacherId());
        return toResponse(departmentRepository.save(department));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DepartmentResponse update(Long id, CreateDepartmentRequest request) {
        Department department = lockDepartment(id);
        department.setName(request.getName());
        changeHeadTeacher(department, request.getHeadTeacherId());
        return toResponse(department);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DepartmentResponse assignHeadTeacher(Long id, AssignDepartmentHeadRequest request) {
        Department department = lockDepartment(id);
        Teacher currentHead = department.getHeadTeacher();
        Long currentHeadId = currentHead == null ? null : currentHead.getId();
        if (!request.teacherId().equals(currentHeadId) && !Objects.equals(request.currentHeadTeacherId(), currentHeadId)) {
            throw new BusinessException("Le chef actuel de cette filière a changé. Rechargez la liste des filières.",
                    HttpStatus.CONFLICT);
        }
        changeHeadTeacher(department, request.teacherId());
        return toResponse(department);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DepartmentResponse removeHeadTeacher(Long id) {
        Department department = lockDepartment(id);
        if (department.getHeadTeacher() == null) {
            throw new BusinessException("Cette filière n'a pas de chef de filière");
        }
        changeHeadTeacher(department, null);
        return toResponse(department);
    }

    private void changeHeadTeacher(Department department, Long teacherId) {
        Teacher oldHead = department.getHeadTeacher();
        Long oldHeadId = oldHead == null ? null : oldHead.getId();
        boolean sameTeacher = Objects.equals(teacherId, oldHeadId);
        if (sameTeacher && (oldHead == null || oldHead.getUser().getRole() == Role.ROLE_HEAD_OF_DEPARTMENT)) return;

        // Keep the lock order consistent when two departments try to exchange heads.
        if (oldHeadId != null && (teacherId == null || oldHeadId < teacherId)) {
            lockTeacher(oldHeadId);
        }
        Teacher newHead = teacherId == null ? null : lockTeacher(teacherId);
        if (oldHeadId != null && teacherId != null && oldHeadId > teacherId) {
            lockTeacher(oldHeadId);
        }

        if (newHead != null) {
            User user = newHead.getUser();
            if (!Boolean.TRUE.equals(user.getEnabled())) {
                throw new BusinessException("Activez le compte de l’enseignant avant de le nommer chef de filière.");
            }
            if (user.getRole() != Role.ROLE_TEACHER && user.getRole() != Role.ROLE_HEAD_OF_DEPARTMENT) {
                throw new BusinessException("Ce compte ne peut pas être nommé chef de filière.");
            }
            boolean leadsOtherDepartment = department.getId() == null
                    ? departmentRepository.existsByHeadTeacherId(teacherId)
                    : departmentRepository.existsByHeadTeacherIdAndIdNot(teacherId, department.getId());
            if (leadsOtherDepartment) {
                throw new BusinessException("Cet enseignant dirige déjà une autre filière.", HttpStatus.CONFLICT);
            }
            user.setRole(Role.ROLE_HEAD_OF_DEPARTMENT);
            notifyAfterCommit(user, NotificationType.HEAD_ASSIGNED,
                    "Vous avez été nommé chef de filière pour la filière « " + department.getName() + " ».");
        }

        if (oldHead != null && !sameTeacher && revokeHeadRole(department, oldHead)) {
            notifyAfterCommit(oldHead.getUser(), NotificationType.HEAD_REMOVED,
                    "Vous retrouvez le rôle d’enseignant. Votre nomination à la filière « "
                            + department.getName() + " » a pris fin.");
        }
        department.setHeadTeacher(newHead);
    }

    private boolean revokeHeadRole(Department department, Teacher teacher) {
        if (departmentRepository.existsByHeadTeacherIdAndIdNot(teacher.getId(), department.getId())) {
            return false;
        }
        teacher.getUser().setRole(Role.ROLE_TEACHER);
        return true;
    }

    private Department lockDepartment(Long id) {
        return departmentRepository.findByIdForHeadChange(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department", id));
    }

    private Teacher lockTeacher(Long id) {
        return teacherRepository.findByIdForHeadChange(id)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher", id));
    }

    private void notifyAfterCommit(User user, NotificationType type, String message) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    notificationService.send(user, type, message);
                } catch (RuntimeException e) {
                    log.warn("Impossible de notifier le changement de chef de filière pour le compte {}", user.getId(), e);
                }
            }
        });
    }

    public DepartmentSummaryResponse getSummary(Long id) {
        Department dept = findById(id);
        int groupCount = studentGroupRepository.findByDepartmentId(id).size();
        int studentCount = studentRepository.findByDepartmentId(id).size();
        return DepartmentSummaryResponse.builder()
                .departmentId(dept.getId())
                .departmentName(dept.getName())
                .groupCount(groupCount)
                .studentCount(studentCount)
                .build();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long id) {
        Department department = lockDepartment(id);
        // Cascade : supprimer tous les groupes (et leurs étudiants via GroupService)
        studentGroupRepository.findByDepartmentId(id)
                .forEach(g -> groupService.delete(g.getId()));
        if (department.getHeadTeacher() != null) {
            revokeHeadRole(department, lockTeacher(department.getHeadTeacher().getId()));
        }
        departmentRepository.delete(department);
    }

    Department findById(Long id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department", id));
    }

    private DepartmentResponse toResponse(Department d) {
        return DepartmentResponse.builder()
                .id(d.getId())
                .name(d.getName())
                .code(d.getCode())
                .headTeacherId(d.getHeadTeacher() != null ? d.getHeadTeacher().getId() : null)
                .headTeacherName(d.getHeadTeacher() != null
                        ? d.getHeadTeacher().getFirstName() + " " + d.getHeadTeacher().getLastName() : null)
                .academicYearId(d.getAcademicYear().getId())
                .academicYearLabel(d.getAcademicYear().getLabel())
                .build();
    }
}
