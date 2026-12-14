package com.est.grademanagement.service;

import com.est.grademanagement.dto.response.StudentImportResultResponse;
import com.est.grademanagement.entity.Teacher;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.Role;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.repository.TeacherRepository;
import com.est.grademanagement.repository.UserRepository;
import com.est.grademanagement.util.ExcelExporter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.EncryptedDocumentException;
import org.apache.poi.ss.usermodel.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class TeacherImportService {

    private static final int MAX_ROWS = 150;
    private static final Pattern MOROCCAN_PHONE = Pattern.compile("(?:0|212)?([5-8]\\d{8})");
    private static final Pattern INTERNATIONAL_PHONE = Pattern.compile("\\+[1-9]\\d{6,14}");
    private static final List<String> OLD_TEMPLATE_EXAMPLE = List.of(
            "Alaoui", "Youssef", "y.alaoui@edu.uiz.ac.ma", "y.alaoui", "Password123!",
            "0661234567", "Informatique", "PES"
    );

    private final ExcelExporter excelExporter;
    private final TeacherRepository teacherRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PlatformTransactionManager transactionManager;

    public byte[] generateTemplate() {
        try {
            return excelExporter.generateTeacherTemplate();
        } catch (IOException e) {
            throw new BusinessException("Erreur lors de la génération du modèle Excel.");
        }
    }

    public StudentImportResultResponse importTeachers(MultipartFile file) {
        List<TeacherRow> rows = parseExcel(file);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        List<String> errors = new ArrayList<>();
        int imported = 0;
        for (TeacherRow row : rows) {
            List<String> rowErrors = validateRow(row);
            if (!rowErrors.isEmpty()) {
                rowErrors.forEach(error -> errors.add(row.message(error)));
                continue;
            }

            try {
                transaction.executeWithoutResult(status -> saveTeacher(row));
            } catch (BusinessException e) {
                errors.add(row.message(e.getMessage()));
                continue;
            } catch (DataIntegrityViolationException e) {
                log.warn("Contrainte de données lors de l'import enseignant, ligne {}", row.line());
                errors.add(row.message("Impossible d’enregistrer la ligne. Vérifiez les doublons et les données."));
                continue;
            }

            imported++;
            emailService.sendTeacherWelcomeEmail(row.email(), row.firstName() + " " + row.lastName(),
                    row.username(), row.password());
        }

        return StudentImportResultResponse.builder()
                .totalRows(rows.size())
                .importedRows(imported)
                .errorRows(rows.size() - imported)
                .errors(errors)
                .build();
    }

    private void saveTeacher(TeacherRow row) {
        if (userRepository.existsByUsername(row.username())) {
            throw new BusinessException("Nom d’utilisateur '" + row.username() + "' déjà utilisé.");
        }
        if (userRepository.existsByEmail(row.email())) {
            throw new BusinessException("E-mail '" + row.email() + "' déjà utilisé.");
        }
        if (teacherRepository.existsByPhone(row.phone())) {
            throw new BusinessException("Téléphone '" + row.phone() + "' déjà utilisé.");
        }

        User user = userRepository.save(User.builder()
                .username(row.username())
                .email(row.email())
                .password(passwordEncoder.encode(row.password()))
                .role(Role.ROLE_TEACHER)
                .build());
        teacherRepository.saveAndFlush(Teacher.builder()
                .user(user)
                .firstName(row.firstName())
                .lastName(row.lastName())
                .phone(row.phone())
                .speciality(row.speciality())
                .grade(row.grade())
                .build());
    }

    private List<TeacherRow> parseExcel(MultipartFile file) {
        List<TeacherRow> result = new ArrayList<>();
        try (var input = file.getInputStream(); Workbook workbook = WorkbookFactory.create(input)) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new BusinessException("Le fichier Excel ne contient aucune feuille.");
            }
            Sheet sheet = workbook.getSheet("Enseignants");
            if (sheet == null) sheet = workbook.getSheetAt(0);
            DataFormatter credentials = new DataFormatter(Locale.ROOT);
            credentials.setUseCachedValuesForFormulaCells(true);
            for (int index = 1; index <= sheet.getLastRowNum(); index++) {
                Row row = sheet.getRow(index);
                if (row == null) continue;
                String[] values = new String[8];
                for (int column = 0; column < values.length; column++) {
                    Cell cell = row.getCell(column);
                    values[column] = switch (column) {
                        case 3 -> credentials.formatCellValue(cell).strip();
                        case 4 -> credentials.formatCellValue(cell);
                        default -> readCell(cell).strip();
                    };
                }
                if (Arrays.stream(values).allMatch(String::isBlank)) continue;
                if (result.size() == MAX_ROWS) {
                    throw new BusinessException("Le fichier ne peut pas dépasser " + MAX_ROWS + " enseignants.");
                }
                result.add(new TeacherRow(index + 1, values[0], values[1], values[2], values[3], values[4],
                        normalizePhone(values[5]), values[6], values[7], OLD_TEMPLATE_EXAMPLE.equals(Arrays.asList(values))));
            }
        } catch (EncryptedDocumentException e) {
            throw new BusinessException("Le fichier Excel est protégé. Retirez le mot de passe du fichier avant de l’importer.");
        } catch (IOException | IllegalArgumentException e) {
            throw new BusinessException("Impossible de lire le fichier. Utilisez un fichier Excel .xlsx ou .xls valide.");
        }
        if (result.isEmpty()) {
            throw new BusinessException("Le fichier ne contient aucun enseignant à importer sous l’en-tête.");
        }
        return result;
    }

    private List<String> validateRow(TeacherRow row) {
        if (row.templateExample()) {
            return List.of("Remplacez la ligne d’exemple du modèle par vos données.");
        }
        List<String> errors = new ArrayList<>();
        checkText(errors, row.lastName(), "Nom", 50);
        checkText(errors, row.firstName(), "Prénom", 50);
        checkText(errors, row.email(), "E-mail", 100);
        checkText(errors, row.username(), "Nom d’utilisateur", 50);
        checkText(errors, row.speciality(), "Spécialité", 100);
        checkText(errors, row.grade(), "Grade", 50);
        if (row.phone().isBlank()) {
            errors.add("Téléphone obligatoire.");
        } else if (!INTERNATIONAL_PHONE.matcher(row.phone()).matches()) {
            errors.add("Téléphone invalide. Saisissez un numéro tel que 0661234567 ou +212661234567.");
        }
        if (row.password().isBlank() || row.password().length() < 8) {
            errors.add("Mot de passe obligatoire, 8 caractères minimum.");
        } else if (row.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            errors.add("Mot de passe trop long (72 octets maximum).");
        }
        return errors;
    }

    private void checkText(List<String> errors, String value, String label, int maxLength) {
        if (value.isBlank()) {
            errors.add(label + " obligatoire.");
        } else if (value.codePointCount(0, value.length()) > maxLength) {
            errors.add(label + " trop long (" + maxLength + " caractères maximum).");
        }
    }

    private String normalizePhone(String value) {
        if (value.startsWith("-")) return value;
        String phone = value.replaceAll("(?U)[\\s().-]", "");
        if (phone.startsWith("00")) return "+" + phone.substring(2);
        Matcher local = MOROCCAN_PHONE.matcher(phone);
        return local.matches() ? "+212" + local.group(1) : phone;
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

    private record TeacherRow(int line, String lastName, String firstName, String email, String username,
                              String password, String phone, String speciality, String grade,
                              boolean templateExample) {
        String message(String detail) {
            return "Ligne " + line + " : " + detail;
        }
    }
}
