package com.est.grademanagement.service;

import com.est.grademanagement.dto.response.RankingEntry;
import com.est.grademanagement.entity.Claim;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.entity.Student;
import com.est.grademanagement.repository.ClaimRepository;
import com.est.grademanagement.repository.GradeRepository;
import com.est.grademanagement.repository.ModuleRepository;
import com.est.grademanagement.repository.StudentRepository;
import com.est.grademanagement.repository.TeacherRepository;
import com.est.grademanagement.util.ExcelExporter;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ExportService {

    private final GradeRepository gradeRepository;
    private final ModuleRepository moduleRepository;
    private final ClaimRepository claimRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final ExcelExporter excelExporter;
    private final TranscriptService transcriptService;
    private final DeliberationService deliberationService;
    private final RankingService rankingService;

    @Transactional
    public byte[] exportTeachersExcel() throws IOException {
        return excelExporter.exportTeachers(teacherRepository.findAll());
    }

    @Transactional
    public byte[] exportStudentsExcel(Long groupId, Long departmentId) throws IOException {
        List<Student> students;
        if (groupId != null) {
            students = studentRepository.findByGroupId(groupId);
        } else if (departmentId != null) {
            students = studentRepository.findByDepartmentId(departmentId);
        } else {
            students = studentRepository.findAll();
        }
        return excelExporter.exportStudents(students);
    }

    @Transactional(readOnly = true)
    public byte[] exportGroupGradesExcel(Long moduleId, Long groupId) throws IOException {
        Module module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Module", moduleId));

        var gradesByStudent = gradeRepository.findByModuleIdAndGroupId(moduleId, groupId).stream()
                .collect(Collectors.toMap(grade -> grade.getStudent().getId(), Function.identity()));
        var students = studentRepository.findByGroupId(groupId).stream()
                .sorted(Comparator.comparing(Student::getLastName)
                        .thenComparing(Student::getFirstName)
                        .thenComparing(Student::getCne))
                .toList();
        return excelExporter.exportGroupGrades(module, students, gradesByStudent);
    }

    public byte[] exportDeliberationPdf(Long deliberationId) {
        return deliberationService.generatePVPdf(deliberationId);
    }

    public byte[] exportTranscriptPdf(Long studentId) {
        return transcriptService.generateTranscriptPdf(studentId);
    }

    public byte[] exportTranscriptPdfForSemester(Long studentId, Long semesterId) {
        return transcriptService.generateTranscriptPdfForSemester(studentId, semesterId);
    }

    @Transactional(readOnly = true)
    public byte[] exportClaimsExcel(Long semesterId, boolean includeInternalIds) throws IOException {
        List<Claim> claims = claimRepository.findBySemesterId(semesterId);
        return excelExporter.exportClaims(claims, includeInternalIds);
    }

    public byte[] exportRankingExcel(Long departmentId, Long semesterId) throws IOException {
        List<RankingEntry> ranking = rankingService.getRankingByDepartment(departmentId, semesterId);

        try (XSSFWorkbook wb = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            Sheet sheet = wb.createSheet("Classement");

            CellStyle headerStyle = wb.createCellStyle();
            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(new XSSFColor(new byte[]{0, 56, (byte) 101}, null));
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);

            String[] cols = {"Rang", "CNE", "Nom & Prénom", "Groupe", "Moyenne", "Résultat", "Compensé"};
            Row header = sheet.createRow(0);
            for (int i = 0; i < cols.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(cols[i]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, i == 2 ? 7000 : 4000);
            }

            int rowIdx = 1;
            for (RankingEntry e : ranking) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(e.getRank());
                row.createCell(1).setCellValue(e.getStudentCne());
                row.createCell(2).setCellValue(e.getStudentName());
                row.createCell(3).setCellValue(e.getGroupName() != null ? e.getGroupName() : "—");
                if (e.getSemesterAverage() != null) {
                    row.createCell(4).setCellValue(e.getSemesterAverage().doubleValue());
                }
                row.createCell(5).setCellValue(e.getResult() != null ? e.getResult().name() : "—");
                row.createCell(6).setCellValue(Boolean.TRUE.equals(e.getIsCompensated()) ? "OUI" : "NON");
            }

            wb.write(out);
            return out.toByteArray();
        }
    }
}
