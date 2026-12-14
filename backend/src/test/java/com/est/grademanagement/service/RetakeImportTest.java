package com.est.grademanagement.service;

import com.est.grademanagement.dto.response.GradeResponse;
import com.est.grademanagement.entity.Grade;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.entity.Semester;
import com.est.grademanagement.entity.Student;
import com.est.grademanagement.entity.StudentGroup;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.GradePeriodType;
import com.est.grademanagement.enums.GradeStatus;
import com.est.grademanagement.repository.GradeRepository;
import com.est.grademanagement.repository.ModuleRepository;
import com.est.grademanagement.repository.StudentGroupRepository;
import com.est.grademanagement.repository.TeacherRepository;
import com.est.grademanagement.util.ExcelExporter;
import com.est.grademanagement.util.ExcelParser;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RetakeImportTest {
    @Mock private GradeService gradeService;
    @Mock private GradeRepository grades;
    @Mock private ModuleRepository modules;
    @Mock private StudentGroupRepository groups;
    @Mock private TeacherRepository teachers;
    @Spy private ExcelExporter excelExporter = new ExcelExporter();
    @Spy private ExcelParser excelParser = new ExcelParser();
    @Spy private GradeCalculationService calculation = new GradeCalculationService();
    @InjectMocks private GradeImportService service;

    @Test
    void downloadsPendingStudentsAndImportsOnlyEligibleCnesOnce() throws Exception {
        var staff = User.builder().id(1L).build();
        var module = Module.builder().id(5L).code("M5").semester(Semester.builder().id(3L).build()).build();
        var group = StudentGroup.builder().id(7L).build();
        var eligible = grade(11L, "ELIGIBLE", GradeStatus.RETAKE, "7", false);
        var failed = grade(12L, "FAILED", GradeStatus.FAILED, "3", false);
        var done = grade(13L, "DONE", GradeStatus.VALIDATED, "7", true);
        when(gradeService.requireRetakeAssignment("staff", 5L, 7L)).thenReturn(staff);
        when(modules.findById(5L)).thenReturn(Optional.of(module));
        when(groups.findById(7L)).thenReturn(Optional.of(group));
        when(grades.findByModuleIdAndGroupId(5L, 7L)).thenReturn(List.of(eligible, failed, done));
        when(gradeService.saveRetake(eligible, new BigDecimal("17.0"), staff))
                .thenReturn(GradeResponse.builder().id(11L).build());
        when(teachers.findAll()).thenReturn(List.of());

        byte[] template = service.generateRetakeTemplate(5L, 7L, "staff");
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(template));
             var out = new ByteArrayOutputStream()) {
            var sheet = workbook.getSheetAt(0);
            assertEquals(1, sheet.getLastRowNum());
            assertEquals("ELIGIBLE", sheet.getRow(1).getCell(0).getStringCellValue());
            sheet.getRow(1).createCell(3).setCellValue(17);
            for (String cne : List.of("FAILED", "DONE", "OTHER_GROUP", "ELIGIBLE")) {
                var row = sheet.createRow(sheet.getLastRowNum() + 1);
                row.createCell(0).setCellValue(cne);
                row.createCell(3).setCellValue(10);
            }
            workbook.write(out);
            var result = service.importRetakes(new MockMultipartFile("file", out.toByteArray()), 5L, 7L, "staff");
            assertEquals(5, result.getTotalRows());
            assertEquals(1, result.getImportedRows());
            assertEquals(4, result.getErrorRows());
        }
        verify(gradeService).checkGradePeriodOpen(3L, GradePeriodType.RETAKE);
        verify(gradeService, times(1)).saveRetake(any(), any(), any());
    }

    private Grade grade(long id, String cne, GradeStatus status, String normalGrade, boolean done) {
        return Grade.builder().id(id)
                .student(Student.builder().cne(cne).firstName("Prénom").lastName("Nom").build())
                .status(status).nfNormal(new BigDecimal(normalGrade)).isRetakeDone(done)
                .build();
    }
}
