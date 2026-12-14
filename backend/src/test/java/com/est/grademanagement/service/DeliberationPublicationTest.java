package com.est.grademanagement.service;

import com.est.grademanagement.entity.*;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.enums.DeliberationResult;
import com.est.grademanagement.enums.DeliberationStatus;
import com.est.grademanagement.enums.Role;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeliberationPublicationTest {
    @Mock private SemesterWorkflowService workflow;
    @Mock private AcademicResultAccess access;
    @Mock private DepartmentRepository departments;
    @Mock private StudentRepository students;
    @Mock private DeliberationRepository deliberations;
    @Mock private ModuleRepository modules;
    @Mock private GradeRepository grades;
    @Mock private NotificationService notifications;
    @InjectMocks private DeliberationService service;

    @Test
    void onlyAdminCanPublishAndBothDepartmentsMustValidateWithCompleteGrades() {
        var admin = User.builder().id(1L).role(Role.ROLE_ADMIN).build();
        var head1 = User.builder().id(2L).role(Role.ROLE_HEAD_OF_DEPARTMENT).build();
        var head2 = User.builder().id(3L).role(Role.ROLE_HEAD_OF_DEPARTMENT).build();
        var year = AcademicYear.builder().id(10L).build();
        var semester = Semester.builder().id(12L).name("S1").academicYear(year).build();
        var first = department(21L, year, head1);
        var second = department(22L, year, head2);
        var a = Student.builder().id(31L).user(User.builder().id(31L).build()).build();
        var b = Student.builder().id(32L).user(User.builder().id(32L).build()).build();
        var aResult = approved(a, head1);
        var bResult = approved(b, head1);

        when(access.currentUser()).thenReturn(head1);
        assertThrows(AccessDeniedException.class, () -> service.publish(12L));
        when(access.currentUser()).thenReturn(admin);
        when(workflow.lockSemester(12L)).thenReturn(semester);
        when(departments.findByAcademicYearId(10L)).thenReturn(List.of(first, second));
        when(students.findByDepartmentIdAndAcademicYearId(21L, 10L)).thenReturn(List.of(a));
        when(students.findByDepartmentIdAndAcademicYearId(22L, 10L)).thenReturn(List.of(b));
        when(deliberations.findBySemesterId(12L)).thenReturn(List.of(aResult, bResult));

        assertThrows(BusinessException.class, () -> service.publish(12L));
        assertNull(semester.getResultsPublishedAt());
        bResult.setValidatedBy(head2);
        var firstModule = Module.builder().id(41L).name("A").department(first).hasTp(false).build();
        var secondModule = Module.builder().id(42L).name("B").department(second).hasTp(true).build();
        when(modules.findBySemesterId(12L)).thenReturn(List.of(firstModule, secondModule));
        var gradeA = grade(a, firstModule);
        var gradeB = grade(b, secondModule);
        when(grades.findAllBySemesterId(12L)).thenReturn(List.of(gradeA, gradeB));
        assertThrows(BusinessException.class, () -> service.publish(12L));
        assertNull(semester.getResultsPublishedAt());
        verifyNoInteractions(notifications);

        gradeB.setTpGrade(BigDecimal.ZERO);
        service.publish(12L);
        assertNotNull(semester.getResultsPublishedAt());
        verify(notifications).sendBatch(eq(List.of(a.getUser(), b.getUser())), any(), anyString());
    }

    private Department department(long id, AcademicYear year, User head) {
        return Department.builder().id(id).code("F" + id).name("Filière")
                .academicYear(year).headTeacher(Teacher.builder().user(head).build()).build();
    }

    private Deliberation approved(Student student, User head) {
        return Deliberation.builder().student(student).validatedBy(head)
                .status(DeliberationStatus.LOCKED).result(DeliberationResult.VALIDATED).build();
    }

    private Grade grade(Student student, Module module) {
        return Grade.builder().student(student).module(module).ccGrade(BigDecimal.TEN)
                .efGrade(BigDecimal.TEN).nfFinal(BigDecimal.TEN).build();
    }
}
