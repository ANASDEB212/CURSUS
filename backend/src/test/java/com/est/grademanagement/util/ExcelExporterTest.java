package com.est.grademanagement.util;

import com.est.grademanagement.entity.Grade;
import com.est.grademanagement.entity.Claim;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.entity.Student;
import com.est.grademanagement.enums.GradeStatus;
import com.est.grademanagement.enums.ClaimType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ExcelExporterTest {

    @Test
    void includesClaimIdsOnlyWhenRequested() throws Exception {
        var module = Module.builder().code("ALGO").name("Algorithmique").build();
        var claim = Claim.builder().id(9001L).student(student(1L)).module(module)
                .type(ClaimType.EF).build();
        var exporter = new ExcelExporter();

        try (var publicWorkbook = new XSSFWorkbook(new ByteArrayInputStream(exporter.exportClaims(List.of(claim), false)));
             var adminWorkbook = new XSSFWorkbook(new ByteArrayInputStream(exporter.exportClaims(List.of(claim), true)))) {
            var publicSheet = publicWorkbook.getSheetAt(0);
            var adminSheet = adminWorkbook.getSheetAt(0);
            assertEquals(11, publicSheet.getRow(0).getPhysicalNumberOfCells());
            assertEquals("CNE", publicSheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("CNE-1", publicSheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals("PENDING", publicSheet.getRow(1).getCell(10).getStringCellValue());
            assertEquals("ID", adminSheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals(9001.0, adminSheet.getRow(1).getCell(0).getNumericCellValue());
        }
    }

    @Test
    void includesUngradedStudentsAndKeepsActualZeroMarks() throws Exception {
        Module module = Module.builder().code("ALGO").hasTp(false).build();
        var roster = List.of(student(1L), student(2L), student(3L));
        var grades = Map.of(
                2L, Grade.builder().nfNormal(BigDecimal.ZERO).nfFinal(BigDecimal.ZERO)
                        .status(GradeStatus.FAILED).build(),
                3L, Grade.builder().ccGrade(BigDecimal.ZERO).nfNormal(BigDecimal.ZERO)
                        .nfFinal(BigDecimal.ZERO).status(GradeStatus.FAILED).build());

        byte[] data = new ExcelExporter().exportGroupGrades(module, roster, grades);

        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(data))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals(4, sheet.getPhysicalNumberOfRows());
            assertEquals("EF", sheet.getRow(0).getCell(4).getStringCellValue());
            for (int index = 1; index <= 2; index++) {
                var row = sheet.getRow(index);
                assertEquals("CNE-" + index, row.getCell(0).getStringCellValue());
                for (int col = 3; col <= 8; col++) {
                    assertNull(row.getCell(col, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL));
                }
            }
            var graded = sheet.getRow(3);
            assertEquals(0.0, graded.getCell(3).getNumericCellValue());
            assertNull(graded.getCell(4, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL));
            assertEquals(0.0, graded.getCell(7).getNumericCellValue());
            assertEquals("FAILED", graded.getCell(8).getStringCellValue());
        }
    }

    private Student student(long id) {
        return Student.builder().id(id).cne("CNE-" + id).firstName("Prénom").lastName("Nom").build();
    }
}
