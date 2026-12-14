package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.UpdateProfileRequest;
import com.est.grademanagement.dto.response.ProfileResponse;
import com.est.grademanagement.entity.Student;
import com.est.grademanagement.entity.Teacher;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.DepartmentRepository;
import com.est.grademanagement.repository.StudentRepository;
import com.est.grademanagement.repository.TeacherRepository;
import com.est.grademanagement.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final DepartmentRepository departmentRepository;

    @Transactional(readOnly = true)
    public ProfileResponse getMyProfile(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        ProfileResponse.ProfileResponseBuilder builder = ProfileResponse.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .role(user.getRole());

        switch (user.getRole()) {
            case ROLE_STUDENT -> studentRepository.findByUserId(user.getId()).ifPresent(s -> {
                builder.firstName(s.getFirstName())
                        .lastName(s.getLastName())
                        .phone(s.getPhone())
                        .cne(s.getCne())
                        .birthDate(s.getBirthDate())
                        .groupName(s.getGroup() != null ? s.getGroup().getName() : null)
                        .departmentName(s.getGroup() != null ? s.getGroup().getDepartment().getName() : null)
                        .academicYearLabel(s.getAcademicYear() != null ? s.getAcademicYear().getLabel() : null);
            });
            case ROLE_TEACHER -> teacherRepository.findByUserId(user.getId()).ifPresent(t -> {
                    builder.firstName(t.getFirstName())
                            .lastName(t.getLastName())
                            .phone(t.getPhone())
                            .speciality(t.getSpeciality())
                            .grade(t.getGrade());
                });
            case ROLE_HEAD_OF_DEPARTMENT -> teacherRepository.findByUserId(user.getId()).ifPresent(t -> {
                    builder.firstName(t.getFirstName())
                            .lastName(t.getLastName())
                            .phone(t.getPhone())
                            .speciality(t.getSpeciality())
                            .grade(t.getGrade());
                    departmentRepository.findByHeadTeacherId(t.getId()).ifPresent(d -> {
                        builder.departmentId(d.getId()).departmentName(d.getName());
                    });
                });
            case ROLE_ADMIN -> builder.firstName("Admin").lastName(user.getUsername());
        }

        return builder.build();
    }

    @Transactional
    public ProfileResponse updateProfile(String username, UpdateProfileRequest request) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (StringUtils.hasText(request.getUsername())
                && !request.getUsername().equals(user.getUsername())) {
            if (userRepository.existsByUsername(request.getUsername())) {
                throw new com.est.grademanagement.exception.BusinessException("Ce nom d'utilisateur est déjà pris");
            }
            user.setUsername(request.getUsername());
        }
        if (StringUtils.hasText(request.getEmail())) user.setEmail(request.getEmail());
        userRepository.save(user);

        switch (user.getRole()) {
            case ROLE_STUDENT -> studentRepository.findByUserId(user.getId()).ifPresent(s -> {
                if (StringUtils.hasText(request.getFirstName())) s.setFirstName(request.getFirstName());
                if (StringUtils.hasText(request.getLastName()))  s.setLastName(request.getLastName());
                if (request.getPhone() != null)                  s.setPhone(request.getPhone());
                studentRepository.save(s);
            });
            case ROLE_TEACHER, ROLE_HEAD_OF_DEPARTMENT ->
                teacherRepository.findByUserId(user.getId()).ifPresent(t -> {
                    if (StringUtils.hasText(request.getFirstName())) t.setFirstName(request.getFirstName());
                    if (StringUtils.hasText(request.getLastName()))  t.setLastName(request.getLastName());
                    if (request.getPhone() != null)                  t.setPhone(request.getPhone());
                    teacherRepository.save(t);
                });
            default -> {}
        }

        return getMyProfile(user.getUsername());
    }
}
