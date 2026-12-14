package com.est.grademanagement.util;

import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Component
@Slf4j
public class ExcelParser {

    public static final String RETAKE_GRADE_HEADER = "Rattrapage (/20)";

    public record RetakeRow(int rowNumber, String cne, BigDecimal grade, List<String> errors) {}

    public record GradeRow(
            int rowNumber,
            String cne,
            String firstName,
            String lastName,
            BigDecimal ccGrade,
            BigDecimal tpGrade,
            BigDecimal efGrade,
            List<String> errors
    ) {
        public boolean isValid() { return errors.isEmpty(); }
    }

    /**
     * Expected format (row 1 = header, skipped):
     * Col 0: CNE | Col 1: Nom | Col 2: Prénom | Col 3: CC | Col 4: TP (optional) | Col 5/4: EF
     */
    public List<GradeRow> parse(MultipartFile file, boolean hasTP) throws IOException {
        List<GradeRow> rows = new ArrayList<>();

        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0);

            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null || isRowEmpty(row)) continue;
                rows.add(parseRow(row, i + 1, hasTP));
            }
        }
        return rows;
    }

    public List<RetakeRow> parseRetakes(MultipartFile file) throws IOException {
        List<RetakeRow> rows = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0);
            Row header = sheet.getRow(0);
            if (header == null || !"CNE".equalsIgnoreCase(readString(header, 0))
                    || !RETAKE_GRADE_HEADER.equalsIgnoreCase(readString(header, 3))) {
                throw new IOException("Utilisez le modèle Excel de rattrapage.");
            }
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                Cell note = row == null ? null : row.getCell(3, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                if (note == null || (note.getCellType() == CellType.STRING && note.getStringCellValue().isBlank())) {
                    continue;
                }

                int rowNumber = i + 1;
                List<String> errors = new ArrayList<>();
                BigDecimal grade = readDecimal(row, 3, rowNumber, "Rattrapage", errors);
                if (grade == null && errors.isEmpty()) {
                    errors.add("Ligne " + rowNumber + " : la note de rattrapage doit être un nombre.");
                }
                String cne = readString(row, 0);
                if (cne == null || cne.isBlank()) errors.add("Ligne " + rowNumber + " : CNE manquant.");
                validateRange(grade, "Rattrapage", rowNumber, errors);
                rows.add(new RetakeRow(rowNumber, cne, grade, errors));
            }
        }
        return rows;
    }

    private GradeRow parseRow(Row row, int rowNum, boolean hasTP) {
        List<String> errors = new ArrayList<>();

        String cne = readString(row, 0);
        String lastName = readString(row, 1);
        String firstName = readString(row, 2);

        if (cne == null || cne.isBlank()) errors.add("Row " + rowNum + ": CNE is missing");
        if (lastName == null || lastName.isBlank()) errors.add("Row " + rowNum + ": Nom is missing");

        BigDecimal cc = readDecimal(row, 3, rowNum, "CC", errors);
        BigDecimal tp = null;
        BigDecimal ef;

        if (hasTP) {
            tp = readDecimal(row, 4, rowNum, "TP", errors);
            ef = readDecimal(row, 5, rowNum, "EF", errors);
        } else {
            ef = readDecimal(row, 4, rowNum, "EF", errors);
        }

        validateRange(cc, "CC", rowNum, errors);
        validateRange(tp, "TP", rowNum, errors);
        validateRange(ef, "EF", rowNum, errors);

        return new GradeRow(rowNum, cne, firstName, lastName, cc, tp, ef, errors);
    }

    private String readString(Row row, int col) {
        Cell cell = row.getCell(col);
        if (cell == null) return null;
        return switch (cell.getCellType()) {
            case STRING  -> cell.getStringCellValue().trim();
            case NUMERIC -> String.valueOf((long) cell.getNumericCellValue());
            default      -> null;
        };
    }

    private BigDecimal readDecimal(Row row, int col, int rowNum, String fieldName, List<String> errors) {
        Cell cell = row.getCell(col);
        if (cell == null || cell.getCellType() == CellType.BLANK) return null;
        try {
            if (cell.getCellType() == CellType.NUMERIC) {
                return BigDecimal.valueOf(cell.getNumericCellValue());
            }
            if (cell.getCellType() == CellType.STRING) {
                String val = cell.getStringCellValue().trim();
                if (val.isBlank()) return null;
                return new BigDecimal(val);
            }
        } catch (NumberFormatException e) {
            errors.add("Row " + rowNum + ": " + fieldName + " is not a valid number");
        }
        return null;
    }

    private void validateRange(BigDecimal value, String field, int rowNum, List<String> errors) {
        if (value == null) return;
        if (value.signum() < 0 || value.compareTo(BigDecimal.valueOf(20)) > 0) {
            errors.add("Row " + rowNum + ": " + field + " must be between 0 and 20 (got " + value + ")");
        }
    }

    private boolean isRowEmpty(Row row) {
        for (int i = 0; i < 6; i++) {
            Cell cell = row.getCell(i);
            if (cell != null && cell.getCellType() != CellType.BLANK) return false;
        }
        return true;
    }
}
