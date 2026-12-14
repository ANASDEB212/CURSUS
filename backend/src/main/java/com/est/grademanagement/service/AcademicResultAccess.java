package com.est.grademanagement.service;

import com.est.grademanagement.entity.Department;
import com.est.grademanagement.entity.Student;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.Role;
import com.est.grademanagement.repository.DepartmentRepository;
import com.est.grademanagement.repository.TeacherRepository;
import com.est.grademanagement.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AcademicResultAccess {
    private final UserRepository users;
    private final TeacherRepository teachers;
    private final DepartmentRepository departments;

    public User currentUser() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) throw new AccessDeniedException("Authentification requise.");
        return users.findByUsername(authentication.getName())
                .orElseThrow(() -> new AccessDeniedException("Compte introuvable."));
    }

    public Department headDepartment(User user) {
        if (user.getRole() != Role.ROLE_HEAD_OF_DEPARTMENT) {
            throw new AccessDeniedException("Cette action est réservée au chef de filière.");
        }
        return teachers.findByUserId(user.getId())
                .flatMap(teacher -> departments.findByHeadTeacherId(teacher.getId()))
                .orElseThrow(() -> new AccessDeniedException("Aucune filière assignée à ce chef."));
    }

    public void requireStudentScope(User user, Student student) {
        if (user.getRole() == Role.ROLE_STUDENT && !user.getId().equals(student.getUser().getId())) {
            throw new AccessDeniedException("Ces résultats appartiennent à un autre étudiant.");
        }
        if (user.getRole() == Role.ROLE_HEAD_OF_DEPARTMENT &&
                (student.getGroup() == null || !headDepartment(user).getId().equals(student.getGroup().getDepartment().getId()))) {
            throw new AccessDeniedException("Cet étudiant n’appartient pas à votre filière.");
        }
    }
}
