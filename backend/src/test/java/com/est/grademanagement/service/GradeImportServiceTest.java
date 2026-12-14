package com.est.grademanagement.service;

import com.est.grademanagement.entity.GradePeriod;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.entity.Semester;
import com.est.grademanagement.entity.StudentGroup;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.GradePeriodType;
import com.est.grademanagement.enums.Role;
import com.est.grademanagement.exception.GradePeriodClosedException;
import com.est.grademanagement.repository.GradePeriodRepository;
import com.est.grademanagement.repository.GradeRepository;
import com.est.grademanagement.repository.ModuleRepository;
import com.est.grademanagement.repository.StudentGroupRepository;
import com.est.grademanagement.repository.StudentRepository;
import com.est.grademanagement.repository.TeacherModuleRepository;
import com.est.grademanagement.repository.UserRepository;
import com.est.grademanagement.util.ExcelExporter;
import com.est.grademanagement.util.ExcelParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GradeImportServiceTest {
    @Mock private UserRepository users;
    @Mock private TeacherModuleRepository assignments;
    @Mock private ModuleRepository modules;
    @Mock private StudentRepository students;
    @Mock private StudentGroupRepository groups;
    @Mock private GradeRepository grades;
    @Mock private GradePeriodRepository periods;
    @Mock private ExcelExporter exporter;
    @Mock private ExcelParser parser;
    @Mock private SemesterWorkflowService workflow;
    @InjectMocks private GradeImportService service;

    private final MockMultipartFile workbook = new MockMultipartFile("file", new byte[0]);

    @BeforeEach
    void headAccount() {
        when(users.findByUsername("chef")).thenReturn(Optional.of(
                User.builder().id(9L).username("chef").role(Role.ROLE_HEAD_OF_DEPARTMENT).build()));
    }

    @Test
    void rejectsBothExcelActionsWithoutTheExactAssignment() {
        assertThrows(AccessDeniedException.class, () -> service.generateTemplate(1L, 3L, "chef"));
        assertThrows(AccessDeniedException.class, () -> service.importGrades(workbook, 1L, 3L, "chef"));
        verify(assignments, times(2)).existsByTeacherUserIdAndModuleIdAndGroupId(9L, 1L, 3L);
        verifyNoInteractions(modules, students, groups, parser, exporter);
    }

    @Test
    void assignedHeadCanDownloadTemplateAndImportOnlyWhenPeriodOpens() throws Exception {
        var module = Module.builder().id(1L).hasTp(false)
                .semester(Semester.builder().id(4L).build()).build();
        when(assignments.existsByTeacherUserIdAndModuleIdAndGroupId(9L, 1L, 2L)).thenReturn(true);
        when(modules.findById(1L)).thenReturn(Optional.of(module));
        when(students.findByGroupId(2L)).thenReturn(List.of());
        when(exporter.generateGradeTemplate(module, List.of())).thenReturn(new byte[]{42});
        assertArrayEquals(new byte[]{42}, service.generateTemplate(1L, 2L, "chef"));

        when(groups.findById(2L)).thenReturn(Optional.of(StudentGroup.builder().id(2L).build()));
        when(periods.findOpenPeriod(eq(4L), eq(GradePeriodType.NORMAL), any()))
                .thenReturn(Optional.empty(), Optional.of(new GradePeriod()));
        assertThrows(GradePeriodClosedException.class, () -> service.importGrades(workbook, 1L, 2L, "chef"));
        verifyNoInteractions(parser);

        when(parser.parse(workbook, false)).thenReturn(List.of());
        service.importGrades(workbook, 1L, 2L, "chef");
        verify(parser).parse(workbook, false);
    }
}
