package com.est.grademanagement.util;

import com.est.grademanagement.dto.response.GradeResponse;
import com.est.grademanagement.dto.response.TranscriptResponse;
import com.est.grademanagement.entity.Deliberation;
import com.est.grademanagement.entity.Grade;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.Border;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Image;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.itextpdf.layout.properties.VerticalAlignment;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
@Slf4j
public class PdfGenerator {

    private static final DeviceRgb PRIMARY_COLOR  = new DeviceRgb(0, 56, 101);   // dark blue
    private static final DeviceRgb HEADER_BG      = new DeviceRgb(0, 102, 179);  // blue
    private static final DeviceRgb ACCENT_COLOR   = new DeviceRgb(230, 240, 255); // light blue bg
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final ClassPathResource UNIVERSITY_LOGO =
            new ClassPathResource("branding/universite-ibn-zohr.png");

    public byte[] generateDeliberationPV(Deliberation d, List<Grade> grades, String signatureHash) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfWriter writer = new PdfWriter(out);
            PdfDocument pdf = new PdfDocument(writer);
            Document document = new Document(pdf, PageSize.A4);
            document.setMargins(36, 36, 36, 36);

            addDeliberationHeader(document, d);
            addStudentInfo(document, d);
            addGradesTable(document, grades);
            addResultSection(document, d);
            addFooter(document, d, signatureHash);

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            log.error("Failed to generate deliberation PDF", e);
            throw new RuntimeException("PDF generation failed", e);
        }
    }

    private void addDeliberationHeader(Document doc, Deliberation d) throws IOException {
        var group = d.getStudent().getGroup();
        String department = group != null ? group.getDepartment().getName() : null;
        addInstitutionHeader(doc, "PROCÈS-VERBAL DE DÉLIBÉRATION", department);

        // Semester + date
        String date = d.getDeliberationDate() != null
                ? d.getDeliberationDate().format(DATE_FMT) : "N/A";
        doc.add(new Paragraph(
                "Semestre : " + d.getSemester().getName()
                + "   |   Année académique : " + d.getSemester().getAcademicYear().getLabel()
                + "   |   Date : " + date)
                .setFontSize(10).setTextAlignment(TextAlignment.CENTER)
                .setFontColor(ColorConstants.DARK_GRAY).setMarginBottom(16));
    }

    private void addStudentInfo(Document doc, Deliberation d) {
        doc.add(sectionTitle("INFORMATIONS ÉTUDIANT"));

        Table t = new Table(UnitValue.createPercentArray(new float[]{1, 1}))
                .setWidth(UnitValue.createPercentValue(100))
                .setMarginBottom(16);

        t.addCell(infoCell("Nom & Prénom",
                d.getStudent().getLastName() + " " + d.getStudent().getFirstName()));
        t.addCell(infoCell("CNE", d.getStudent().getCne()));
        t.addCell(infoCell("Filière", d.getStudent().getGroup() != null
                ? d.getStudent().getGroup().getDepartment().getName() : "—"));
        t.addCell(infoCell("Groupe",
                d.getStudent().getGroup() != null ? d.getStudent().getGroup().getName() : "—"));
        doc.add(t);
    }

    private void addGradesTable(Document doc, List<Grade> grades) {
        doc.add(sectionTitle("DÉTAIL DES NOTES"));

        boolean hasTP = grades.stream().anyMatch(g -> Boolean.TRUE.equals(g.getModule().getHasTp()));
        int cols = hasTP ? 8 : 7;
        float[] widths = hasTP
                ? new float[]{3, 1, 1, 1, 1, 1, 1, 1.5f}
                : new float[]{3, 1, 1, 1, 1, 1, 1.5f};

        Table t = new Table(UnitValue.createPercentArray(widths))
                .setWidth(UnitValue.createPercentValue(100))
                .setMarginBottom(16);

        // Column headers
        String[] headers = hasTP
                ? new String[]{"Module", "Coef", "CC", "TP", "EF", "NF Normal", "Rattrapage", "NF Final"}
                : new String[]{"Module", "Coef", "CC", "EF", "NF Normal", "Rattrapage", "NF Final"};

        for (String h : headers) {
            t.addHeaderCell(new Cell().add(new Paragraph(h).setBold().setFontSize(9)
                    .setFontColor(ColorConstants.WHITE))
                    .setBackgroundColor(HEADER_BG).setPadding(5)
                    .setTextAlignment(TextAlignment.CENTER)
                    .setBorder(Border.NO_BORDER));
        }

        // Data rows
        for (Grade g : grades) {
            boolean failed = g.getNfFinal() != null && g.getNfFinal().doubleValue() < 4;
            boolean retake = g.getNfFinal() != null
                    && g.getNfFinal().doubleValue() >= 4 && g.getNfFinal().doubleValue() < 10;

            DeviceRgb rowBg = failed ? new DeviceRgb(255, 230, 230)
                    : retake ? new DeviceRgb(255, 250, 220) : new DeviceRgb(255, 255, 255);

            t.addCell(gradeCell(g.getModule().getCode() + " - " + g.getModule().getName(),
                    rowBg, TextAlignment.LEFT));
            t.addCell(gradeCell(fmt(g.getModule().getCoefModule()), rowBg, TextAlignment.CENTER));
            t.addCell(gradeCell(fmt(g.getCcGrade()), rowBg, TextAlignment.CENTER));
            if (hasTP) {
                t.addCell(gradeCell(g.getModule().getHasTp() ? fmt(g.getTpGrade()) : "—",
                        rowBg, TextAlignment.CENTER));
            }
            t.addCell(gradeCell(fmt(g.getEfGrade()), rowBg, TextAlignment.CENTER));
            t.addCell(gradeCell(fmt(g.getNfNormal()), rowBg, TextAlignment.CENTER));
            t.addCell(gradeCell(Boolean.TRUE.equals(g.getIsRetakeDone()) ? fmt(g.getRetakeGrade()) : "—",
                    rowBg, TextAlignment.CENTER));
            t.addCell(gradeCell(fmt(g.getNfFinal()), rowBg, TextAlignment.CENTER));
        }

        doc.add(t);
    }

    private void addResultSection(Document doc, Deliberation d) {
        doc.add(sectionTitle("RÉSULTAT"));

        Table t = new Table(UnitValue.createPercentArray(new float[]{1, 1, 1}))
                .setWidth(UnitValue.createPercentValue(100))
                .setMarginBottom(20);

        String avg = d.getSemesterAverage() != null ? d.getSemesterAverage() + " / 20" : "—";
        t.addCell(resultCell("Moyenne du semestre", avg));
        t.addCell(resultCell("Compensation", Boolean.TRUE.equals(d.getIsCompensated()) ? "OUI" : "NON"));

        String resultLabel = d.getResult() != null ? d.getResult().name() : "—";
        DeviceRgb resultColor = d.getResult() == null ? new DeviceRgb(128, 128, 128)
                : switch (d.getResult()) {
                    case VALIDATED   -> new DeviceRgb(0, 150, 0);
                    case COMPENSATED -> new DeviceRgb(200, 140, 0);
                    case FAILED      -> new DeviceRgb(200, 0, 0);
                };

        t.addCell(new Cell().add(new Paragraph("DÉCISION\n" + resultLabel)
                .setBold().setFontSize(11).setFontColor(resultColor)
                .setTextAlignment(TextAlignment.CENTER))
                .setPadding(8).setBorder(new SolidBorder(resultColor, 2)));

        doc.add(t);
    }

    private void addFooter(Document doc, Deliberation d, String hash) {
        doc.add(new Paragraph().setBorderTop(new SolidBorder(PRIMARY_COLOR, 1f)).setMarginTop(8));

        Table footer = new Table(UnitValue.createPercentArray(new float[]{1, 1}))
                .setWidth(UnitValue.createPercentValue(100));

        String validatedBy = d.getValidatedBy() != null ? d.getValidatedBy().getUsername() : "—";
        footer.addCell(noBorderCell(new Paragraph("Validé par : " + validatedBy)
                .setFontSize(9).setFontColor(ColorConstants.DARK_GRAY)));

        footer.addCell(noBorderCell(new Paragraph("Signature numérique (SHA-256) :\n" + hash)
                .setFontSize(7).setFontColor(ColorConstants.GRAY)
                .setTextAlignment(TextAlignment.RIGHT)));

        doc.add(footer);
    }

    // ─── formatting helpers ───────────────────────

    private Paragraph sectionTitle(String text) {
        return new Paragraph(text).setBold().setFontSize(11)
                .setFontColor(PRIMARY_COLOR).setMarginBottom(6);
    }

    private Cell noBorderCell(Paragraph p) {
        return new Cell().add(p).setBorder(Border.NO_BORDER).setPadding(4);
    }

    private Cell infoCell(String label, String value) {
        return new Cell().add(new Paragraph(label + " : ").setBold().setFontSize(9)
                .add(value)).setBackgroundColor(ACCENT_COLOR)
                .setPadding(6).setBorder(new SolidBorder(ColorConstants.LIGHT_GRAY, 0.5f));
    }

    private Cell gradeCell(String value, DeviceRgb bg, TextAlignment align) {
        return new Cell().add(new Paragraph(value != null ? value : "—").setFontSize(9))
                .setBackgroundColor(bg).setPadding(4)
                .setTextAlignment(align)
                .setBorder(new SolidBorder(ColorConstants.LIGHT_GRAY, 0.5f));
    }

    private Cell resultCell(String label, String value) {
        return new Cell().add(new Paragraph(label + "\n").setFontSize(9).setFontColor(ColorConstants.GRAY)
                .add(new Paragraph(value).setBold().setFontSize(12)))
                .setBackgroundColor(ACCENT_COLOR).setPadding(8)
                .setTextAlignment(TextAlignment.CENTER)
                .setBorder(new SolidBorder(ColorConstants.LIGHT_GRAY, 0.5f));
    }

    // ─── Transcript PDF ───────────────────────────

    public byte[] generateTranscript(TranscriptResponse t) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfWriter writer = new PdfWriter(out);
            PdfDocument pdf = new PdfDocument(writer);
            Document document = new Document(pdf, PageSize.A4);
            document.setMargins(36, 36, 36, 36);

            addTranscriptHeader(document, t);
            addTranscriptStudentInfo(document, t);

            for (TranscriptResponse.SemesterTranscript sem : t.getSemesters()) {
                addTranscriptSemester(document, sem);
            }

            addTranscriptCumulative(document, t);
            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            log.error("Failed to generate transcript PDF", e);
            throw new RuntimeException("PDF generation failed", e);
        }
    }

    private void addTranscriptHeader(Document doc, TranscriptResponse t) throws IOException {
        addInstitutionHeader(doc, "RELEVÉ DE NOTES", t.getDepartmentName());

        if (t.getAcademicYearLabel() != null) {
            doc.add(new Paragraph("Année académique : " + t.getAcademicYearLabel())
                    .setFontSize(10).setTextAlignment(TextAlignment.CENTER)
                    .setFontColor(ColorConstants.DARK_GRAY).setMarginBottom(16));
        }
    }

    private void addInstitutionHeader(Document doc, String title, String department) throws IOException {
        Table header = new Table(UnitValue.createPercentArray(new float[]{1, 6}))
                .setWidth(UnitValue.createPercentValue(100));

        Image logo = new Image(ImageDataFactory.create(UNIVERSITY_LOGO.getContentAsByteArray()))
                .scaleToFit(68, 68);
        header.addCell(new Cell().add(logo).setBorder(Border.NO_BORDER).setPadding(0)
                .setVerticalAlignment(VerticalAlignment.MIDDLE));

        Cell institution = noBorderCell(new Paragraph("Université Ibn Zohr")
                .setFontSize(10).setFontColor(PRIMARY_COLOR).setMargin(0))
                .setVerticalAlignment(VerticalAlignment.MIDDLE);
        institution.add(new Paragraph("École Supérieure de Technologie de Laâyoune")
                .setBold().setFontSize(13).setFontColor(PRIMARY_COLOR).setMargin(0));
        if (department != null && !department.isBlank()) {
            institution.add(new Paragraph("Filière : " + department)
                    .setFontSize(9).setFontColor(ColorConstants.DARK_GRAY).setMargin(0));
        }
        header.addCell(institution);
        doc.add(header);

        doc.add(new Paragraph(title).setBold().setFontSize(16)
                .setFontColor(PRIMARY_COLOR).setTextAlignment(TextAlignment.CENTER)
                .setMarginTop(6).setMarginBottom(4));
        doc.add(new Paragraph().setBorderBottom(new SolidBorder(PRIMARY_COLOR, 2f)).setMarginBottom(12));

    }

    private void addTranscriptStudentInfo(Document doc, TranscriptResponse t) {
        doc.add(sectionTitle("INFORMATIONS ÉTUDIANT"));

        Table info = new Table(UnitValue.createPercentArray(new float[]{1, 1}))
                .setWidth(UnitValue.createPercentValue(100)).setMarginBottom(16);

        info.addCell(infoCell("Nom & Prénom", t.getLastName() + " " + t.getFirstName()));
        info.addCell(infoCell("CNE", t.getStudentCne()));
        info.addCell(infoCell("Date de naissance",
                t.getBirthDate() != null ? t.getBirthDate().format(DATE_FMT) : "—"));
        info.addCell(infoCell("Groupe", t.getGroupName() != null ? t.getGroupName() : "—"));

        doc.add(info);
    }

    private void addTranscriptSemester(Document doc, TranscriptResponse.SemesterTranscript sem) {
        doc.add(sectionTitle("Semestre " + sem.getSemesterNumber() + " — " + sem.getSemesterName()));

        boolean hasTP = sem.getGrades().stream().anyMatch(g -> g.getTpGrade() != null);
        float[] widths = hasTP
                ? new float[]{3, 1, 1, 1, 1, 1, 1.5f}
                : new float[]{3, 1, 1, 1, 1, 1.5f};
        String[] hdrs = hasTP
                ? new String[]{"Module", "CC", "TP", "EF", "NF Normal", "Rattrapage", "NF Final"}
                : new String[]{"Module", "CC", "EF", "NF Normal", "Rattrapage", "NF Final"};

        Table t = new Table(UnitValue.createPercentArray(widths))
                .setWidth(UnitValue.createPercentValue(100)).setMarginBottom(8);

        for (String h : hdrs) {
            t.addHeaderCell(new Cell().add(new Paragraph(h).setBold().setFontSize(9)
                    .setFontColor(ColorConstants.WHITE))
                    .setBackgroundColor(HEADER_BG).setPadding(4)
                    .setTextAlignment(TextAlignment.CENTER).setBorder(Border.NO_BORDER));
        }

        for (GradeResponse g : sem.getGrades()) {
            double nf = g.getNfFinal() != null ? g.getNfFinal().doubleValue() : -1;
            DeviceRgb rowBg = nf < 0 ? new DeviceRgb(255, 255, 255)
                    : nf < 4  ? new DeviceRgb(255, 230, 230)
                    : nf < 10 ? new DeviceRgb(255, 250, 220)
                    : new DeviceRgb(255, 255, 255);

            t.addCell(gradeCell(g.getModuleCode() + " — " + g.getModuleName(), rowBg, TextAlignment.LEFT));
            t.addCell(gradeCell(fmt(g.getCcGrade()), rowBg, TextAlignment.CENTER));
            if (hasTP) {
                t.addCell(gradeCell(fmt(g.getTpGrade()), rowBg, TextAlignment.CENTER));
            }
            t.addCell(gradeCell(fmt(g.getEfGrade()), rowBg, TextAlignment.CENTER));
            t.addCell(gradeCell(fmt(g.getNfNormal()), rowBg, TextAlignment.CENTER));
            t.addCell(gradeCell(Boolean.TRUE.equals(g.getIsRetakeDone()) ? fmt(g.getRetakeGrade()) : "—",
                    rowBg, TextAlignment.CENTER));
            t.addCell(gradeCell(fmt(g.getNfFinal()), rowBg, TextAlignment.CENTER));
        }

        doc.add(t);

        // Semester summary row
        String avgStr = sem.getSemesterAverage() != null ? sem.getSemesterAverage() + " / 20" : "—";
        String resultStr = sem.getResult() != null ? sem.getResult() : "PENDING";
        DeviceRgb resultColor = switch (resultStr) {
            case "VALIDATED"   -> new DeviceRgb(0, 150, 0);
            case "COMPENSATED" -> new DeviceRgb(200, 140, 0);
            case "FAILED"      -> new DeviceRgb(200, 0, 0);
            default            -> new DeviceRgb(128, 128, 128);
        };

        doc.add(new Paragraph("Moyenne : " + avgStr
                + "   |   Résultat : " + resultStr
                + (Boolean.TRUE.equals(sem.getIsCompensated()) ? "   |   Compensé : OUI" : ""))
                .setFontSize(9).setFontColor(resultColor)
                .setTextAlignment(TextAlignment.RIGHT).setMarginBottom(16));
    }

    private void addTranscriptCumulative(Document doc, TranscriptResponse t) {
        doc.add(new Paragraph().setBorderTop(new SolidBorder(PRIMARY_COLOR, 1f)).setMarginTop(8));
        String cum = t.getCumulativeAverage() != null ? t.getCumulativeAverage() + " / 20" : "—";
        doc.add(new Paragraph("MOYENNE CUMULATIVE : " + cum)
                .setBold().setFontSize(13).setFontColor(PRIMARY_COLOR)
                .setTextAlignment(TextAlignment.CENTER).setMarginTop(8));
    }

    // ─── formatting helpers ───────────────────────

    private String fmt(Object value) {
        return value != null ? value.toString() : "—";
    }
}
