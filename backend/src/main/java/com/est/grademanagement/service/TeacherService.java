package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.CreateTeacherRequest;
import com.est.grademanagement.dto.request.UpdateTeacherRequest;
import com.est.grademanagement.dto.response.TeacherModuleResponse;
import com.est.grademanagement.dto.response.TeacherResponse;
import com.est.grademanagement.dto.response.TeacherSummaryResponse;
import com.est.grademanagement.entity.Department;
import com.est.grademanagement.entity.Teacher;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.Role;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.AuditLogRepository;
import com.est.grademanagement.repository.DepartmentRepository;
import com.est.grademanagement.repository.StudentGroupRepository;
import com.est.grademanagement.repository.StudentRepository;
import com.est.grademanagement.repository.TeacherModuleRepository;
import com.est.grademanagement.repository.TeacherRepository;
import com.est.grademanagement.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TeacherService {

    private final TeacherRepository teacherRepository;
    private final UserRepository userRepository;
    private final TeacherModuleRepository teacherModuleRepository;
    private final DepartmentRepository departmentRepository;
    private final StudentGroupRepository studentGroupRepository;
    private final StudentRepository studentRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final GroupService groupService;

    public List<TeacherResponse> getAll() {
        return teacherRepository.findAll().stream().map(this::toResponse).toList();
    }

    public TeacherResponse getById(Long id) {
        return toResponse(findById(id));
    }

    public List<TeacherModuleResponse> getMyModules(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
        Teacher teacher = teacherRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No teacher linked to user: " + username));
        return teacherModuleRepository.findByTeacherId(teacher.getId()).stream()
                .map(tm -> TeacherModuleResponse.builder()
                        .moduleId(tm.getModule().getId())
                        .moduleName(tm.getModule().getName())
                        .moduleCode(tm.getModule().getCode())
                        .semesterId(tm.getModule().getSemester().getId())
                        .semesterName(tm.getModule().getSemester().getName())
                        .groupId(tm.getGroup().getId())
                        .groupName(tm.getGroup().getName())
                        .build())
                .toList();
    }

    public TeacherSummaryResponse getSummary(Long id) {
        Teacher teacher = findById(id);

        Optional<Department> headedDept = departmentRepository.findByHeadTeacherId(id);
        int moduleCount = teacherModuleRepository.findByTeacherId(id).size();
        int departmentGroupCount = headedDept
                .map(d -> studentGroupRepository.findByDepartmentId(d.getId()).size()).orElse(0);
        int departmentStudentCount = headedDept
                .map(d -> studentRepository.findByDepartmentId(d.getId()).size()).orElse(0);

        return TeacherSummaryResponse.builder()
                .teacherId(teacher.getId())
                .teacherName(teacher.getFirstName() + " " + teacher.getLastName())
                .headOfDepartmentName(headedDept.map(Department::getName).orElse(null))
                .moduleCount(moduleCount)
                .departmentGroupCount(departmentGroupCount)
                .departmentStudentCount(departmentStudentCount)
                .build();
    }

    @Transactional
    public TeacherResponse create(CreateTeacherRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new BusinessException("Nom d'utilisateur déjà pris : " + request.getUsername());
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException("Email déjà utilisé : " + request.getEmail());
        }
        if (request.getPhone() != null && !request.getPhone().isBlank()
                && teacherRepository.existsByPhone(request.getPhone())) {
            throw new BusinessException("Numéro de téléphone déjà utilisé : " + request.getPhone());
        }

        String rawPassword = request.getPassword();

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(rawPassword))
                .role(Role.ROLE_TEACHER)
                .build();
        userRepository.save(user);

        Teacher teacher = Teacher.builder()
                .user(user)
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .speciality(request.getSpeciality())
                .grade(request.getGrade())
                .phone(request.getPhone())
                .build();

        TeacherResponse response = toResponse(teacherRepository.save(teacher));

        emailService.sendTeacherWelcomeEmail(
                request.getEmail(),
                request.getFirstName() + " " + request.getLastName(),
                request.getUsername(),
                rawPassword
        );

        return response;
    }

    @Transactional
    public TeacherResponse update(Long id, UpdateTeacherRequest request) {
        Teacher teacher = findById(id);

        if (request.getPhone() != null && !request.getPhone().isBlank()
                && !request.getPhone().equals(teacher.getPhone())
                && teacherRepository.existsByPhoneAndIdNot(request.getPhone(), id)) {
            throw new BusinessException("Numéro de téléphone déjà utilisé : " + request.getPhone());
        }

        teacher.setFirstName(request.getFirstName());
        teacher.setLastName(request.getLastName());
        teacher.setSpeciality(request.getSpeciality());
        teacher.setGrade(request.getGrade());
        teacher.setPhone(request.getPhone());
        return toResponse(teacherRepository.save(teacher));
    }

    @Transactional
    public TeacherResponse setEnabled(Long id, boolean enabled) {
        Teacher teacher = findById(id);
        teacher.getUser().setEnabled(enabled);
        userRepository.save(teacher.getUser());
        return toResponse(teacher);
    }

    @Transactional
    public void delete(Long id) {
        Teacher teacher = findById(id);
        User user = teacher.getUser();

        // Si chef de filière → cascade delete filière, groupes, étudiants
        departmentRepository.findByHeadTeacherId(id).ifPresent(dept -> {
            studentGroupRepository.findByDepartmentId(dept.getId())
                    .forEach(g -> groupService.delete(g.getId()));
            departmentRepository.delete(dept);
        });

        // Preserve audit history by nullifying the performed_by reference
        auditLogRepository.nullifyPerformedBy(user.getId());

        // Remove module assignments
        teacherModuleRepository.deleteAll(teacherModuleRepository.findByTeacherId(id));

        teacherRepository.delete(teacher);
        userRepository.delete(user);
    }

    Teacher findById(Long id) {
        return teacherRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher", id));
    }

    private TeacherResponse toResponse(Teacher t) {
        return TeacherResponse.builder()
                .id(t.getId())
                .firstName(t.getFirstName())
                .lastName(t.getLastName())
                .speciality(t.getSpeciality())
                .grade(t.getGrade())
                .phone(t.getPhone())
                .username(t.getUser().getUsername())
                .email(t.getUser().getEmail())
                .enabled(t.getUser().getEnabled())
                .role(t.getUser().getRole())
                .build();
    }
}
