package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.CreateStudentRequest;
import com.est.grademanagement.dto.request.UpdateStudentRequest;
import com.est.grademanagement.dto.response.StudentResponse;
import com.est.grademanagement.entity.AcademicYear;
import com.est.grademanagement.entity.Student;
import com.est.grademanagement.entity.StudentGroup;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.Role;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class StudentService {

    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final StudentGroupRepository groupRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    @Transactional(readOnly = true)
    public List<StudentResponse> getAll() {
        return studentRepository.findAll().stream().map(this::toResponse).toList();
    }

    public StudentResponse getById(Long id) {
        return toResponse(findById(id));
    }

    public List<StudentResponse> getByDepartment(Long departmentId) {
        return studentRepository.findByDepartmentId(departmentId).stream().map(this::toResponse).toList();
    }

    public StudentResponse getByUsername(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
        Student student = studentRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No student linked to user: " + username));
        return toResponse(student);
    }

    @Transactional
    public StudentResponse create(CreateStudentRequest request) {
        StudentGroup group = groupRepository.findById(request.getGroupId())
                .orElseThrow(() -> new ResourceNotFoundException("Group", request.getGroupId()));
        AcademicYear academicYear = group.getAcademicYear();
        if (request.getAcademicYearId() != null && !academicYear.getId().equals(request.getAcademicYearId())) {
            throw new BusinessException("L’année universitaire doit correspondre à celle du groupe sélectionné.");
        }
        if (request.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException("Le mot de passe dépasse la limite de 72 octets.");
        }
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new BusinessException("Nom d'utilisateur déjà pris : " + request.getUsername());
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException("Email déjà utilisé : " + request.getEmail());
        }
        if (studentRepository.existsByCne(request.getCne())) {
            throw new BusinessException("CNE déjà utilisé : " + request.getCne());
        }
        if (request.getCin() != null && !request.getCin().isBlank()
                && studentRepository.existsByCin(request.getCin())) {
            throw new BusinessException("CIN déjà utilisé : " + request.getCin());
        }
        if (request.getPhone() != null && !request.getPhone().isBlank()
                && studentRepository.existsByPhone(request.getPhone())) {
            throw new BusinessException("Numéro de téléphone déjà utilisé : " + request.getPhone());
        }

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.ROLE_STUDENT)
                .build();
        userRepository.save(user);

        Student student = Student.builder()
                .user(user)
                .cne(request.getCne())
                .cin(request.getCin())
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .birthDate(request.getBirthDate())
                .phone(request.getPhone())
                .group(group)
                .academicYear(academicYear)
                .build();

        StudentResponse response = toResponse(studentRepository.save(student));

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    emailService.sendStudentWelcomeEmail(request.getEmail(),
                            request.getFirstName() + " " + request.getLastName(),
                            request.getUsername(), request.getPassword());
                } catch (RuntimeException e) {
                    log.warn("Impossible de programmer l’e-mail de bienvenue pour l’étudiant {}", response.getId(), e);
                }
            }
        });

        return response;
    }

    @Transactional
    public StudentResponse update(Long id, UpdateStudentRequest request) {
        Student student = findById(id);

        if (request.getEmail() != null && !request.getEmail().equals(student.getUser().getEmail())
                && userRepository.existsByEmailAndIdNot(request.getEmail(), student.getUser().getId())) {
            throw new BusinessException("Email déjà utilisé : " + request.getEmail());
        }
        if (request.getCin() != null && !request.getCin().isBlank()
                && !request.getCin().equals(student.getCin())
                && studentRepository.existsByCinAndIdNot(request.getCin(), id)) {
            throw new BusinessException("CIN déjà utilisé : " + request.getCin());
        }
        if (request.getPhone() != null && !request.getPhone().isBlank()
                && !request.getPhone().equals(student.getPhone())
                && studentRepository.existsByPhoneAndIdNot(request.getPhone(), id)) {
            throw new BusinessException("Numéro de téléphone déjà utilisé : " + request.getPhone());
        }

        student.setFirstName(request.getFirstName());
        student.setLastName(request.getLastName());
        student.setCin(request.getCin());
        student.setPhone(request.getPhone());
        student.setBirthDate(request.getBirthDate());

        if (request.getEmail() != null) {
            student.getUser().setEmail(request.getEmail());
            userRepository.save(student.getUser());
        }
        if (request.getGroupId() != null) {
            StudentGroup group = groupRepository.findById(request.getGroupId())
                    .orElseThrow(() -> new ResourceNotFoundException("Group", request.getGroupId()));
            student.setGroup(group);
        }
        return toResponse(studentRepository.save(student));
    }

    @Transactional
    public StudentResponse setEnabled(Long id, boolean enabled) {
        Student student = findById(id);
        student.getUser().setEnabled(enabled);
        userRepository.save(student.getUser());
        return toResponse(student);
    }

    @Transactional
    public void delete(Long id) {
        Student student = findById(id);
        User user = student.getUser();
        studentRepository.delete(student);
        userRepository.delete(user);
    }

    @Transactional
    public StudentResponse changeGroup(Long studentId, Long groupId) {
        Student student = findById(studentId);
        StudentGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group", groupId));
        student.setGroup(group);
        return toResponse(studentRepository.save(student));
    }

    private Student findById(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student", id));
    }

    private StudentResponse toResponse(Student s) {
        return StudentResponse.builder()
                .id(s.getId())
                .cne(s.getCne())
                .cin(s.getCin())
                .firstName(s.getFirstName())
                .lastName(s.getLastName())
                .birthDate(s.getBirthDate())
                .phone(s.getPhone())
                .username(s.getUser().getUsername())
                .email(s.getUser().getEmail())
                .groupId(s.getGroup() != null ? s.getGroup().getId() : null)
                .groupName(s.getGroup() != null ? s.getGroup().getName() : null)
                .departmentName(s.getGroup() != null ? s.getGroup().getDepartment().getName() : null)
                .academicYearId(s.getAcademicYear() != null ? s.getAcademicYear().getId() : null)
                .academicYearLabel(s.getAcademicYear() != null ? s.getAcademicYear().getLabel() : null)
                .enabled(s.getUser().getEnabled())
                .build();
    }
}
