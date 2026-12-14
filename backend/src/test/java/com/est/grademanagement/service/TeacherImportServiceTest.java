package com.est.grademanagement.service;

import com.est.grademanagement.entity.User;
import com.est.grademanagement.repository.TeacherRepository;
import com.est.grademanagement.repository.UserRepository;
import com.est.grademanagement.util.ExcelExporter;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TeacherImportServiceTest {
    @Test
    void preservesThePasswordAndFormattedIdentifierFromExcel() throws Exception {
        var users = mock(UserRepository.class);
        when(users.save(any(User.class))).thenAnswer(call -> call.getArgument(0));
        var transactions = mock(PlatformTransactionManager.class);
        when(transactions.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var encoder = new BCryptPasswordEncoder(4);
        var exporter = new ExcelExporter();
        var service = new TeacherImportService(exporter, mock(TeacherRepository.class), users,
                encoder, mock(EmailService.class), transactions);
        String password = "  Teacher123!  ";

        byte[] excel;
        try (var workbook = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Enseignants");
            sheet.createRow(0);
            var row = sheet.createRow(1);
            row.createCell(0).setCellValue("Exemple");
            row.createCell(1).setCellValue("Test");
            row.createCell(2).setCellValue("enseignant@example.test");
            var identifier = row.createCell(3);
            identifier.setCellValue(123);
            var format = workbook.createCellStyle();
            format.setDataFormat(workbook.createDataFormat().getFormat("000000"));
            identifier.setCellStyle(format);
            row.createCell(4).setCellValue(password);
            row.createCell(5).setCellValue("0661234567");
            row.createCell(6).setCellValue("Informatique");
            row.createCell(7).setCellValue("PES");
            workbook.write(output);
            excel = output.toByteArray();
        }

        var result = service.importTeachers(new MockMultipartFile("file", excel));
        assertEquals(1, result.getImportedRows());
        var saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertEquals("000123", saved.getValue().getUsername());
        assertTrue(encoder.matches(password, saved.getValue().getPassword()));
    }
}
