package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.CreateStudentRequest;
import com.est.grademanagement.dto.response.StudentImportResultResponse;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import com.est.grademanagement.repository.StudentGroupRepository;
import com.est.grademanagement.util.ExcelExporter;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.EncryptedDocumentException;
import org.apache.poi.ss.usermodel.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class StudentImportService {

    private static final int MAX_ROWS = 150;
    private static final List<String> OLD_TEMPLATE_EXAMPLE = List.of("E123456789", "Alaoui", "Youssef",
            "y.alaoui@edu.uiz.ac.ma", "y.alaoui", "Password123!", "AB123456", "0661234567", "2002-05-15");
    private static final List<DateTimeFormatter> BIRTH_DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("d-M-uuuu").withResolverStyle(ResolverStyle.STRICT));

    private final ExcelExporter excelExporter;
    private final StudentGroupRepository groupRepository;
    private final StudentService studentService;
    private final Validator validator;

    public byte[] generateTemplate() {
        try {
            return excelExporter.generateStudentTemplate();
        } catch (IOException e) {
            throw new BusinessException("Erreur lors de la génération du modèle Excel.");
        }
    }

    public StudentImportResultResponse importStudents(MultipartFile file, Long groupId, Long academicYearId) {
        Long groupYearId = groupRepository.findAcademicYearIdByGroupId(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group", groupId));
        if (academicYearId != null && !groupYearId.equals(academicYearId)) {
            throw new BusinessException("L’année universitaire doit correspondre à celle du groupe sélectionné.");
        }

        List<ExcelRow> rows = parseExcel(file);
        List<String> errors = new ArrayList<>();
        int imported = 0;
        for (ExcelRow row : rows) {
            try {
                CreateStudentRequest request = toRequest(row.cells(), groupId, groupYearId);
                List<String> violations = validator.validate(request).stream()
                        .map(ConstraintViolation::getMessage).distinct().sorted().toList();
                if (!violations.isEmpty()) {
                    violations.forEach(message -> errors.add(row.message(message)));
                    continue;
                }
                // StudentService creates the account and the student in one transaction per row.
                studentService.create(request);
                imported++;
            } catch (BusinessException e) {
                errors.add(row.message(e.getMessage()));
            } catch (DataIntegrityViolationException e) {
                log.warn("Contrainte de données lors de l’import étudiant, ligne {}", row.line());
                errors.add(row.message("Impossible d’enregistrer la ligne. Vérifiez les doublons et les données."));
            }
        }
        return StudentImportResultResponse.builder()
                .totalRows(rows.size())
                .importedRows(imported)
                .errorRows(rows.size() - imported)
                .errors(errors)
                .build();
    }

    private List<ExcelRow> parseExcel(MultipartFile file) {
        List<ExcelRow> rows = new ArrayList<>();
        try (var input = file.getInputStream(); Workbook workbook = WorkbookFactory.create(input)) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new BusinessException("Le fichier Excel ne contient aucune feuille.");
            }
            Sheet sheet = workbook.getSheet("Étudiants");
            if (sheet == null) sheet = workbook.getSheetAt(0);
            for (int index = 1; index <= sheet.getLastRowNum(); index++) {
                Row row = sheet.getRow(index);
                if (row == null) continue;
                String[] cells = new String[9];
                for (int column = 0; column < cells.length; column++) {
                    cells[column] = readCell(row.getCell(column)).strip();
                }
                if (Arrays.stream(cells).allMatch(String::isBlank)) continue;
                if (rows.size() == MAX_ROWS) {
                    throw new BusinessException("Le fichier ne peut pas dépasser " + MAX_ROWS + " étudiants.");
                }
                rows.add(new ExcelRow(index + 1, cells));
            }
        } catch (EncryptedDocumentException e) {
            throw new BusinessException("Retirez le mot de passe du fichier Excel avant de l’importer.");
        } catch (IOException | IllegalArgumentException e) {
            throw new BusinessException("Impossible de lire le fichier. Utilisez un fichier Excel .xlsx ou .xls valide.");
        }
        if (rows.isEmpty()) {
            throw new BusinessException("Le fichier ne contient aucun étudiant à importer sous l’en-tête.");
        }
        return rows;
    }

    private CreateStudentRequest toRequest(String[] cells, Long groupId, Long groupYearId) {
        if (OLD_TEMPLATE_EXAMPLE.equals(Arrays.asList(cells))) {
            throw new BusinessException("Remplacez la ligne d’exemple du modèle par vos données.");
        }
        CreateStudentRequest request = new CreateStudentRequest();
        request.setCne(cells[0]);
        request.setLastName(cells[1]);
        request.setFirstName(cells[2]);
        request.setEmail(cells[3]);
        request.setUsername(cells[4]);
        request.setPassword(cells[5]);
        request.setCin(cells[6]);
        request.setPhone(cells[7]);
        request.setBirthDate(parseBirthDate(cells[8]));
        request.setGroupId(groupId);
        request.setAcademicYearId(groupYearId);
        return request;
    }

    private LocalDate parseBirthDate(String value) {
        if (value.isBlank()) return null;
        for (DateTimeFormatter formatter : BIRTH_DATE_FORMATS) {
            try {
                return LocalDate.parse(value, formatter);
            } catch (DateTimeParseException ignored) {
                // Try the next supported date format.
            }
        }
        throw new BusinessException("Date de naissance invalide. Exemple : 2005-05-15 ou 15/05/2005.");
    }

    private String readCell(Cell cell) {
        if (cell == null) return "";
        CellType type = cell.getCellType() == CellType.FORMULA
                ? cell.getCachedFormulaResultType() : cell.getCellType();
        return switch (type) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    yield cell.getLocalDateTimeCellValue().toLocalDate().toString();
                }
                double number = cell.getNumericCellValue();
                yield number % 1 == 0 ? Long.toString((long) number) : Double.toString(number).replace('.', ',');
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> "";
        };
    }

    private record ExcelRow(int line, String[] cells) {
        String message(String detail) {
            return "Ligne " + line + " : " + detail;
        }
    }
}
