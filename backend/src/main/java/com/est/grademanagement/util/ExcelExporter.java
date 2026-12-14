package com.est.grademanagement.util;

import com.est.grademanagement.entity.Grade;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.entity.Student;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Component
public class ExcelExporter {

    // ── Student import template ───────────────────────

    public byte[] generateStudentTemplate() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            XSSFSheet sheet = workbook.createSheet("Étudiants");
            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle textStyle = workbook.createCellStyle();
            textStyle.setDataFormat(workbook.createDataFormat().getFormat("@"));
            for (int column : new int[]{0, 6, 7}) {
                sheet.setDefaultColumnStyle(column, textStyle);
            }

            String[] cols = {"CNE*", "Nom*", "Prénom*", "Email*", "Nom d'utilisateur*",
                    "Mot de passe*", "CIN*", "Téléphone*", "Date de naissance*"};
            int[] widths = {4000, 5000, 5000, 7000, 6000, 6000, 4000, 4000, 7000};

            Row header = sheet.createRow(0);
            for (int i = 0; i < cols.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(cols[i]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, widths[i]);
            }

            XSSFSheet info = workbook.createSheet("Instructions");
            info.createRow(0).createCell(0).setCellValue("* Champs obligatoires");
            info.createRow(1).createCell(0).setCellValue("Maximum 150 étudiants par fichier");
            info.createRow(2).createCell(0).setCellValue("Saisissez les étudiants à partir de la ligne 2 dans la feuille Étudiants");
            info.createRow(3).createCell(0).setCellValue("Date de naissance : par exemple 2005-05-15 ou 15/05/2005");
            info.createRow(4).createCell(0).setCellValue("Mot de passe : minimum 8 caractères");
            info.createRow(5).createCell(0).setCellValue("CNE, CIN et Téléphone doivent être uniques dans le système");
            info.createRow(6).createCell(0).setCellValue("Téléphone marocain : par exemple 0661234567 ou +212661234567");
            info.setColumnWidth(0, 15000);

            workbook.write(out);
            return out.toByteArray();
        }
    }

    // ── Grade import template ──────────────────────────

    public byte[] generateGradeTemplate(Module module, List<Student> students) throws IOException {
        return generateGradeTemplate(module, students, false);
    }

    public byte[] generateRetakeTemplate(Module module, List<Student> students) throws IOException {
        return generateGradeTemplate(module, students, true);
    }

    private byte[] generateGradeTemplate(Module module, List<Student> students, boolean retake) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            XSSFSheet sheet = workbook.createSheet((retake ? "Rattrapage - " : "Notes - ") + module.getCode());

            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle lockedStyle = createLockedStyle(workbook);

            // Header row
            Row header = sheet.createRow(0);
            String[] cols = retake ? new String[]{"CNE", "Nom", "Prénom", ExcelParser.RETAKE_GRADE_HEADER}
                    : module.getHasTp()
                    ? new String[]{"CNE", "Nom", "Prénom", "CC (/20)", "TP (/20)", "EF (/20)"}
                    : new String[]{"CNE", "Nom", "Prénom", "CC (/20)", "EF (/20)"};

            for (int i = 0; i < cols.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(cols[i]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, i < 3 || retake ? 5000 : 3500);
            }

            // Student rows (CNE, Nom, Prénom pre-filled and locked visually)
            int rowIdx = 1;
            for (Student s : students) {
                Row row = sheet.createRow(rowIdx++);
                setLockedCell(row, 0, s.getCne(), lockedStyle);
                setLockedCell(row, 1, s.getLastName(), lockedStyle);
                setLockedCell(row, 2, s.getFirstName(), lockedStyle);
            }

            // Module info on second sheet
            XSSFSheet info = workbook.createSheet("Info");
            info.createRow(0).createCell(0).setCellValue("Module: " + module.getName() + " (" + module.getCode() + ")");
            if (retake) {
                info.createRow(1).createCell(0).setCellValue("Saisissez la note de rattrapage sur 20. Les lignes sans note sont ignorées.");
            } else {
                info.createRow(1).createCell(0).setCellValue("Coef CC: " + module.getCoefCc()
                        + "  |  Coef EF: " + module.getCoefEf()
                        + (Boolean.TRUE.equals(module.getHasTp()) ? "  |  Coef TP: " + module.getCoefTp() : ""));
                info.createRow(2).createCell(0).setCellValue("Notes entre 0 et 20. Laisser vide si absent.");
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }

    // ── Students export ───────────────────────────────

    public byte[] exportStudents(List<Student> students) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            XSSFSheet sheet = workbook.createSheet("Étudiants");
            CellStyle headerStyle = createHeaderStyle(workbook);

            String[] cols = {"CNE", "Nom", "Prénom", "Email", "Nom d'utilisateur",
                    "Téléphone", "CIN", "Date de naissance", "Groupe", "Filière", "Année académique", "Statut"};
            int[] widths = {4000, 5000, 5000, 7000, 6000, 4000, 4000, 5000, 4000, 6000, 6000, 3500};

            Row header = sheet.createRow(0);
            for (int i = 0; i < cols.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(cols[i]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, widths[i]);
            }

            int rowIdx = 1;
            for (Student s : students) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(s.getCne() != null ? s.getCne() : "");
                row.createCell(1).setCellValue(s.getLastName() != null ? s.getLastName() : "");
                row.createCell(2).setCellValue(s.getFirstName() != null ? s.getFirstName() : "");
                row.createCell(3).setCellValue(s.getUser() != null ? s.getUser().getEmail() : "");
                row.createCell(4).setCellValue(s.getUser() != null ? s.getUser().getUsername() : "");
                row.createCell(5).setCellValue(s.getPhone() != null ? s.getPhone() : "");
                row.createCell(6).setCellValue(s.getCin() != null ? s.getCin() : "");
                row.createCell(7).setCellValue(s.getBirthDate() != null ? s.getBirthDate().toString() : "");
                row.createCell(8).setCellValue(s.getGroup() != null ? s.getGroup().getName() : "");
                row.createCell(9).setCellValue(s.getGroup() != null && s.getGroup().getDepartment() != null
                        ? s.getGroup().getDepartment().getName() : "");
                row.createCell(10).setCellValue(s.getAcademicYear() != null ? s.getAcademicYear().getLabel() : "");
                row.createCell(11).setCellValue(s.getUser() != null && Boolean.TRUE.equals(s.getUser().getEnabled())
                        ? "Actif" : "Inactif");
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }

    // ── Grades export (group) ──────────────────────────

    public byte[] exportGroupGrades(Module module, List<Student> students, Map<Long, Grade> gradesByStudent)
            throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            XSSFSheet sheet = workbook.createSheet("Notes - " + module.getCode());
            CellStyle headerStyle = createHeaderStyle(workbook);

            boolean hasTp = Boolean.TRUE.equals(module.getHasTp());
            String[] cols = hasTp
                    ? new String[]{"CNE", "Nom", "Prénom", "CC", "TP", "EF", "NF Normal", "Rattrapage", "NF Final", "Statut"}
                    : new String[]{"CNE", "Nom", "Prénom", "CC", "EF", "NF Normal", "Rattrapage", "NF Final", "Statut"};

            Row header = sheet.createRow(0);
            for (int i = 0; i < cols.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(cols[i]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, i < 3 ? 5000 : 3200);
            }

            int rowIdx = 1;
            for (Student student : students) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(student.getCne());
                row.createCell(1).setCellValue(student.getLastName());
                row.createCell(2).setCellValue(student.getFirstName());

                Grade g = gradesByStudent.get(student.getId());
                if (g == null || (g.getCcGrade() == null
                        && (!hasTp || g.getTpGrade() == null)
                        && g.getEfGrade() == null && g.getRetakeGrade() == null)) {
                    continue;
                }

                int col = 3;
                setNumeric(row, col++, g.getCcGrade());
                if (hasTp) setNumeric(row, col++, g.getTpGrade());
                setNumeric(row, col++, g.getEfGrade());
                setNumeric(row, col++, g.getNfNormal());
                setNumeric(row, col++, g.getRetakeGrade());
                setNumeric(row, col++, g.getNfFinal());
                row.createCell(col).setCellValue(g.getStatus() != null ? g.getStatus().name() : "");
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }

    // ── Teacher import template ───────────────────────

    public byte[] generateTeacherTemplate() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            XSSFSheet sheet = workbook.createSheet("Enseignants");
            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle textStyle = workbook.createCellStyle();
            textStyle.setDataFormat(workbook.createDataFormat().getFormat("@"));
            sheet.setDefaultColumnStyle(3, textStyle);
            sheet.setDefaultColumnStyle(4, textStyle);
            sheet.setDefaultColumnStyle(5, textStyle);

            String[] cols = {"Nom*", "Prénom*", "Email*", "Nom d'utilisateur*",
                    "Mot de passe*", "Téléphone*", "Spécialité*", "Grade*"};
            int[] widths = {5000, 5000, 7000, 6000, 6000, 4000, 6000, 4000};

            Row header = sheet.createRow(0);
            for (int i = 0; i < cols.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(cols[i]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, widths[i]);
            }

            XSSFSheet info = workbook.createSheet("Instructions");
            info.createRow(0).createCell(0).setCellValue("* Champs obligatoires");
            info.createRow(1).createCell(0).setCellValue("Maximum 150 enseignants par fichier");
            info.createRow(2).createCell(0).setCellValue("Saisissez les enseignants à partir de la ligne 2 dans la feuille Enseignants");
            info.createRow(3).createCell(0).setCellValue("Mot de passe : minimum 8 caractères");
            info.createRow(4).createCell(0).setCellValue("Téléphone unique, par exemple 0661234567 ou +212661234567");
            info.setColumnWidth(0, 15000);

            workbook.write(out);
            return out.toByteArray();
        }
    }

    // ── Teachers export ───────────────────────────────

    public byte[] exportTeachers(List<com.est.grademanagement.entity.Teacher> teachers) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            XSSFSheet sheet = workbook.createSheet("Enseignants");
            CellStyle headerStyle = createHeaderStyle(workbook);

            String[] cols = {"Nom", "Prénom", "Email", "Nom d'utilisateur",
                    "Téléphone", "Spécialité", "Grade", "Statut"};
            int[] widths = {5000, 5000, 7000, 6000, 4000, 6000, 4000, 3500};

            Row header = sheet.createRow(0);
            for (int i = 0; i < cols.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(cols[i]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, widths[i]);
            }

            int rowIdx = 1;
            for (com.est.grademanagement.entity.Teacher t : teachers) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(t.getLastName() != null ? t.getLastName() : "");
                row.createCell(1).setCellValue(t.getFirstName() != null ? t.getFirstName() : "");
                row.createCell(2).setCellValue(t.getUser() != null ? t.getUser().getEmail() : "");
                row.createCell(3).setCellValue(t.getUser() != null ? t.getUser().getUsername() : "");
                row.createCell(4).setCellValue(t.getPhone() != null ? t.getPhone() : "");
                row.createCell(5).setCellValue(t.getSpeciality() != null ? t.getSpeciality() : "");
                row.createCell(6).setCellValue(t.getGrade() != null ? t.getGrade() : "");
                row.createCell(7).setCellValue(t.getUser() != null && Boolean.TRUE.equals(t.getUser().getEnabled())
                        ? "Actif" : "Inactif");
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }

    // ── Claims export ──────────────────────────────────

    public byte[] exportClaims(List<com.est.grademanagement.entity.Claim> claims, boolean includeInternalIds)
            throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            XSSFSheet sheet = workbook.createSheet("Réclamations");
            CellStyle headerStyle = createHeaderStyle(workbook);

            String[] cols = {"CNE", "Étudiant", "Module", "Type", "Description",
                    "Demandé", "Décision Enseignant", "Décision Chef", "Ancien Note", "Nouveau Note", "Statut"};
            Row header = sheet.createRow(0);
            int column = 0;
            if (includeInternalIds) {
                Cell idHeader = header.createCell(column++);
                idHeader.setCellValue("ID");
                idHeader.setCellStyle(headerStyle);
                sheet.setColumnWidth(0, 4500);
            }
            for (String label : cols) {
                Cell cell = header.createCell(column);
                cell.setCellValue(label);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(column++, 4500);
            }

            int rowIdx = 1;
            for (com.est.grademanagement.entity.Claim c : claims) {
                Row row = sheet.createRow(rowIdx++);
                column = 0;
                if (includeInternalIds) row.createCell(column++).setCellValue(c.getId());
                row.createCell(column++).setCellValue(c.getStudent().getCne());
                row.createCell(column++).setCellValue(c.getStudent().getLastName() + " " + c.getStudent().getFirstName());
                row.createCell(column++).setCellValue(c.getModule().getCode() + " - " + c.getModule().getName());
                row.createCell(column++).setCellValue(c.getType().name());
                row.createCell(column++).setCellValue(c.getDescription() != null ? c.getDescription() : "");
                setNumeric(row, column++, c.getRequestedGrade());
                row.createCell(column++).setCellValue(c.getTeacherDecision() != null ? c.getTeacherDecision() : "");
                row.createCell(column++).setCellValue(c.getHeadDecision() != null ? c.getHeadDecision() : "");
                setNumeric(row, column++, c.getOldGrade());
                setNumeric(row, column++, c.getNewGrade());
                row.createCell(column).setCellValue(c.getStatus().name());
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }

    // ── helpers ───────────────────────────────────────

    private CellStyle createHeaderStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        Font font = wb.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(new byte[]{0, 56, (byte) 101}, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.THIN);
        return style;
    }

    private CellStyle createLockedStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        style.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 230, (byte) 240, (byte) 255}, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private void setLockedCell(Row row, int col, String value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value != null ? value : "");
        cell.setCellStyle(style);
    }

    private void setNumeric(Row row, int col, BigDecimal value) {
        Cell cell = row.createCell(col);
        if (value != null) cell.setCellValue(value.doubleValue());
    }
}
