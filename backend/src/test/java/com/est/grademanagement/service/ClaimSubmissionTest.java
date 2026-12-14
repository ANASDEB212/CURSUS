package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.ClaimRequest;
import com.est.grademanagement.entity.Claim;
import com.est.grademanagement.entity.ClaimPeriod;
import com.est.grademanagement.entity.Grade;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.entity.Semester;
import com.est.grademanagement.entity.Student;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.ClaimType;
import com.est.grademanagement.enums.GradePeriodType;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.repository.ClaimPeriodRepository;
import com.est.grademanagement.repository.ClaimRepository;
import com.est.grademanagement.repository.DeliberationRepository;
import com.est.grademanagement.repository.GradeRepository;
import com.est.grademanagement.repository.StudentRepository;
import com.est.grademanagement.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClaimSubmissionTest {
    @Mock private ClaimRepository claims;
    @Mock private ClaimPeriodRepository periods;
    @Mock private GradeRepository grades;
    @Mock private StudentRepository students;
    @Mock private UserRepository users;
    @Mock private DeliberationRepository deliberations;
    @Mock private SemesterWorkflowService workflow;
    @Mock private NotificationService notifications;
    @InjectMocks private ClaimService service;

    @Test
    void acceptsThreeDifferentTypesAndRejectsDuplicatesAndFourthClaimAcrossSessions() {
        var user = User.builder().id(1L).build();
        var student = Student.builder().id(2L).build();
        var semester = Semester.builder().id(3L).build();
        var module = Module.builder().id(4L).semester(semester).hasTp(true).build();
        var grade = Grade.builder().id(5L).student(student).module(module).build();
        var period = ClaimPeriod.builder().openDate(LocalDateTime.now().minusHours(1))
                .closeDate(LocalDateTime.now().plusHours(1)).build();
        var submitted = new ArrayList<ClaimType>();
        when(users.findByUsername("student")).thenReturn(Optional.of(user));
        when(students.findByUserId(1L)).thenReturn(Optional.of(student));
        when(grades.findById(5L)).thenReturn(Optional.of(grade));
        when(workflow.lockSemester(3L)).thenReturn(semester);
        when(periods.findBySemesterIdAndTypeAndIsActiveTrue(eq(3L), any()))
                .thenReturn(Optional.of(period));
        when(claims.findTypesByStudentAndModule(2L, 4L)).thenReturn(submitted);
        when(claims.save(any(Claim.class))).thenAnswer(invocation -> {
            Claim claim = invocation.getArgument(0);
            submitted.add(claim.getType());
            return claim;
        });

        service.submitClaim("student", request(ClaimType.CC, GradePeriodType.NORMAL));
        var duplicate = assertThrows(BusinessException.class,
                () -> service.submitClaim("student", request(ClaimType.CC, GradePeriodType.RETAKE)));
        assertTrue(duplicate.getMessage().contains("de ce type"));

        service.submitClaim("student", request(ClaimType.EF, GradePeriodType.NORMAL));
        service.submitClaim("student", request(ClaimType.NF_CALCUL, GradePeriodType.RETAKE));
        var fourth = assertThrows(BusinessException.class,
                () -> service.submitClaim("student", request(ClaimType.TP, GradePeriodType.RETAKE)));
        assertTrue(fourth.getMessage().contains("limite de trois"));
        assertEquals(List.of(ClaimType.CC, ClaimType.EF, ClaimType.NF_CALCUL), submitted);
    }

    private ClaimRequest request(ClaimType type, GradePeriodType session) {
        var request = new ClaimRequest();
        request.setGradeId(5L);
        request.setType(type);
        request.setPeriodType(session);
        return request;
    }
}
