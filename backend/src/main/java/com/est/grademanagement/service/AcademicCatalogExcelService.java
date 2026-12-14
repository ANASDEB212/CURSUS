package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.*;
import com.est.grademanagement.dto.response.StudentImportResultResponse;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.exception.ResourceNotFoundException;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.apache.poi.EncryptedDocumentException;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AcademicCatalogExcelService {
    private static final int MAX_ROWS = 150;
    private static final String DATA_SHEET = "Données";

    private final AcademicYearService years;
    private final DepartmentService departments;
    private final GroupService groups;
    private final ModuleService modules;
    private final SemesterService semesters;
    private final TeacherService teachers;
    private final Validator validator;

    public enum Catalog {
        YEARS("academic-years", CreateAcademicYearRequest.class, "label", "startDate", "endDate"),
        DEPARTMENTS("departments", CreateDepartmentRequest.class, "name", "code", "headTeacherId", "academicYearId"),
        GROUPS("groups", CreateGroupRequest.class, "name", "departmentId", "academicYearId"),
        MODULES("modules", CreateModuleRequest.class, "name", "code", "departmentId", "semesterId",
                "coefModule", "hasTp", "coefCc", "coefTp", "coefEf"),
        SEMESTERS("semesters", CreateSemesterRequest.class, "name", "number", "academicYearId", "startDate", "endDate");

        private final String path;
        private final Class<?> requestType;
        private final List<String> columns;

        Catalog(String path, Class<?> requestType, String... columns) {
            this.path = path;
            this.requestType = requestType;
            this.columns = List.of(columns);
        }

        public static Catalog fromPath(String path) {
            return Arrays.stream(values()).filter(catalog -> catalog.path.equals(path)).findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Catalogue inconnu"));
        }
    }

    public byte[] workbook(Catalog catalog, boolean template) {
        try (var workbook = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(DATA_SHEET);
            CellStyle text = workbook.createCellStyle();
            text.setDataFormat(workbook.createDataFormat().getFormat("@"));
            CellStyle header = workbook.createCellStyle();
            Font bold = workbook.createFont();
            bold.setBold(true);
            header.setFont(bold);

            writeRow(sheet.createRow(0), catalog.columns);
            for (int index = 0; index < catalog.columns.size(); index++) {
                sheet.getRow(0).getCell(index).setCellStyle(header);
                sheet.setColumnWidth(index, 25 * 256);
                sheet.setDefaultColumnStyle(index, text);
            }
            sheet.createFreezePane(0, 1);
            if (!template) {
                int index = 1;
                for (Object entry : entries(catalog)) {
                    var properties = new BeanWrapperImpl(entry);
                    writeRow(sheet.createRow(index++),
                            catalog.columns.stream().map(properties::getPropertyValue).toList());
                }
            }

            Sheet instructions = workbook.createSheet("Instructions");
            writeRow(instructions.createRow(0), List.of("Ne modifiez pas les en-têtes. Import : 150 lignes maximum."));
            writeRow(instructions.createRow(1), List.of("L’import crée de nouveaux éléments. Il ne remplace pas les éléments existants."));
            writeRow(instructions.createRow(2), List.of("Dates : AAAA-MM-JJ ou cellules de date Excel."));
            writeRow(instructions.createRow(3), List.of("Copiez les identifiants des références depuis la feuille Références, si applicable."));
            if (catalog == Catalog.MODULES) {
                writeRow(instructions.createRow(4), List.of("hasTp : Oui ou Non. Si Non, laisser coefTp vide ou à zéro. CC + TP + EF = 1."));
            }
            instructions.setColumnWidth(0, 100 * 256);
            writeReferences(workbook, catalog);
            workbook.write(output);
            return output.toByteArray();
        } catch (IOException ex) {
            throw new BusinessException("Impossible de générer le fichier Excel.");
        }
    }

    public StudentImportResultResponse importRows(Catalog catalog, MultipartFile file) {
        List<ImportRow> rows = readRows(catalog, file);
        var errors = new ArrayList<String>();
        int imported = 0;
        for (ImportRow row : rows) {
            try {
                Object request = toRequest(catalog, row);
                create(catalog, request);
                imported++;
            } catch (BusinessException | ResourceNotFoundException ex) {
                errors.add("Ligne " + row.number + " : " + ex.getMessage());
            } catch (DataIntegrityViolationException ex) {
                errors.add("Ligne " + row.number + " : impossible d’enregistrer les données. Vérifiez les doublons et les valeurs.");
            }
        }
        return StudentImportResultResponse.builder()
                .totalRows(rows.size()).importedRows(imported).errorRows(rows.size() - imported).errors(errors).build();
    }

    private List<ImportRow> readRows(Catalog catalog, MultipartFile file) {
        var rows = new ArrayList<ImportRow>();
        try (var input = file.getInputStream(); Workbook workbook = WorkbookFactory.create(input)) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new BusinessException("Le fichier Excel ne contient aucune feuille.");
            }
            Sheet sheet = workbook.getSheet(DATA_SHEET);
            if (sheet == null) sheet = workbook.getSheetAt(0);
            var formatter = new DataFormatter(Locale.ROOT);
            formatter.setUseCachedValuesForFormulaCells(true);
            Map<String, Integer> columns = readHeaders(sheet.getRow(0), catalog, formatter);
            for (Row row : sheet) {
                if (row.getRowNum() == 0) continue;
                var values = new LinkedHashMap<String, String>();
                columns.forEach((name, index) -> values.put(name, readCell(row.getCell(index), name, formatter)));
                if (values.values().stream().allMatch(String::isBlank)) continue;
                if (rows.size() == MAX_ROWS) {
                    throw new BusinessException("Le fichier ne peut pas dépasser " + MAX_ROWS + " lignes.");
                }
                rows.add(new ImportRow(row.getRowNum() + 1, values));
            }
        } catch (EncryptedDocumentException ex) {
            throw new BusinessException("Le fichier Excel est protégé par un mot de passe.");
        } catch (IOException | IllegalArgumentException ex) {
            throw new BusinessException("Impossible de lire le fichier. Utilisez le modèle Excel du catalogue.");
        }
        if (rows.isEmpty()) throw new BusinessException("Le fichier ne contient aucune ligne à importer.");
        return rows;
    }

    private Map<String, Integer> readHeaders(Row header, Catalog catalog, DataFormatter formatter) {
        var columns = new LinkedHashMap<String, Integer>();
        if (header != null) {
            for (Cell cell : header) {
                String name = formatter.formatCellValue(cell).strip();
                if (name.isEmpty()) continue;
                if (!catalog.columns.contains(name) || columns.putIfAbsent(name, cell.getColumnIndex()) != null) {
                    throw new BusinessException("En-tête inattendu ou en double : " + name);
                }
            }
        }
        var missing = catalog.columns.stream().filter(name -> !columns.containsKey(name)).toList();
        if (!missing.isEmpty()) {
            throw new BusinessException("Colonnes manquantes : " + String.join(", ", missing));
        }
        return columns;
    }

    private String readCell(Cell cell, String name, DataFormatter formatter) {
        if (cell == null) return "";
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        if (type == CellType.NUMERIC) {
            if (name.endsWith("Date") && DateUtil.isCellDateFormatted(cell)) {
                return cell.getLocalDateTimeCellValue().toLocalDate().toString();
            }
            if (name.endsWith("Id") || name.startsWith("coef") || name.equals("number")) {
                return BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            }
        }
        return formatter.formatCellValue(cell).strip();
    }

    private Object toRequest(Catalog catalog, ImportRow row) {
        Object request = BeanUtils.instantiateClass(catalog.requestType);
        var properties = new BeanWrapperImpl(request);
        if (catalog == Catalog.MODULES) {
            properties.setPropertyValue("hasTp", parseBoolean(row.values.get("hasTp")));
        }
        row.values.forEach((name, value) -> {
            if (value.isBlank() || name.equals("hasTp")) return;
            if (name.equals("coefTp") && Boolean.FALSE.equals(properties.getPropertyValue("hasTp"))) return;
            try {
                Class<?> type = properties.getPropertyType(name);
                Object parsed = value;
                if (type == Long.class) parsed = Long.valueOf(value);
                if (type == Integer.class) parsed = Integer.valueOf(value);
                if (type == LocalDate.class) parsed = LocalDate.parse(value);
                if (type == BigDecimal.class) parsed = new BigDecimal(value.replace(',', '.'));
                properties.setPropertyValue(name, parsed);
            } catch (IllegalArgumentException | DateTimeParseException ex) {
                throw new BusinessException("Valeur invalide pour " + name + ".");
            }
        });
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new BusinessException(violations.stream()
                    .map(violation -> violation.getPropertyPath() + " : " + violation.getMessage())
                    .sorted().collect(Collectors.joining(" · ")));
        }
        return request;
    }

    private boolean parseBoolean(String value) {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "oui", "yes", "true", "1" -> true;
            case "non", "no", "false", "0", "" -> false;
            default -> throw new BusinessException("hasTp : saisissez Oui ou Non.");
        };
    }

    private void create(Catalog catalog, Object request) {
        switch (catalog) {
            case YEARS -> years.create((CreateAcademicYearRequest) request);
            case DEPARTMENTS -> departments.create((CreateDepartmentRequest) request);
            case GROUPS -> groups.create((CreateGroupRequest) request);
            case MODULES -> modules.create((CreateModuleRequest) request);
            case SEMESTERS -> semesters.create((CreateSemesterRequest) request);
        }
    }

    private List<?> entries(Catalog catalog) {
        return switch (catalog) {
            case YEARS -> years.getAll();
            case DEPARTMENTS -> departments.getAll();
            case GROUPS -> groups.getAll();
            case MODULES -> modules.getAll();
            case SEMESTERS -> semesters.getAll();
        };
    }

    private void writeReferences(Workbook workbook, Catalog catalog) {
        if (catalog == Catalog.YEARS) return;
        Sheet sheet = workbook.createSheet("Références");
        writeRow(sheet.createRow(0), List.of("Colonne", "ID", "Libellé"));
        if (catalog.columns.contains("academicYearId")) {
            years.getAll().forEach(year -> reference(sheet, "academicYearId", year.getId(), year.getLabel()));
        }
        if (catalog.columns.contains("departmentId")) {
            departments.getAll().forEach(department -> reference(sheet, "departmentId", department.getId(),
                    department.getCode() + " · " + department.getName() + " · " + department.getAcademicYearLabel()));
        }
        if (catalog.columns.contains("semesterId")) {
            semesters.getAll().forEach(semester -> reference(sheet, "semesterId", semester.getId(),
                    semester.getName() + " · " + semester.getAcademicYearLabel()));
        }
        if (catalog.columns.contains("headTeacherId")) {
            teachers.getAll().forEach(teacher -> reference(sheet, "headTeacherId", teacher.getId(),
                    teacher.getFirstName() + " " + teacher.getLastName()));
        }
        sheet.setColumnWidth(0, 22 * 256);
        sheet.setColumnWidth(2, 60 * 256);
    }

    private void reference(Sheet sheet, String column, Long id, String label) {
        writeRow(sheet.createRow(sheet.getLastRowNum() + 1), List.of(column, id, label));
    }

    private void writeRow(Row row, List<?> values) {
        for (int index = 0; index < values.size(); index++) {
            Object value = values.get(index);
            if (value == null) continue;
            String text = value instanceof BigDecimal decimal ? decimal.toPlainString() : value.toString();
            row.createCell(index).setCellValue(text);
        }
    }

    private record ImportRow(int number, Map<String, String> values) {}
}
