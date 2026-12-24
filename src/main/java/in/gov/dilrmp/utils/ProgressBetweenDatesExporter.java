package in.gov.dilrmp.utils;

import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Document;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;
import in.gov.dilrmp.services.dolr.ProgressBetweenDatesService.Cell;
import in.gov.dilrmp.services.dolr.ProgressBetweenDatesService.ComponentTable;
import in.gov.dilrmp.services.dolr.ProgressBetweenDatesService.Level;
import in.gov.dilrmp.services.dolr.ProgressBetweenDatesService.Report;
import in.gov.dilrmp.services.dolr.ProgressBetweenDatesService.Row;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

public final class ProgressBetweenDatesExporter {

    private static final Font TITLE_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 11, Font.BOLD);
    private static final Font SUB_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 9, Font.BOLD);
    private static final Font SECTION_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 9, Font.BOLD, new BaseColor(23, 62, 120));
    private static final Font HEADER_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 7, Font.BOLD);
    private static final Font DATA_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 7, Font.NORMAL);
    private static final Font TOTAL_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 7, Font.BOLD);
    private static final Font UP_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 7, Font.BOLD, new BaseColor(0, 120, 50));
    private static final Font DOWN_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 7, Font.BOLD, new BaseColor(190, 30, 30));
    private static final BaseColor HEADER_BG = new BaseColor(255, 244, 214);
    private static final BaseColor TOTAL_BG = new BaseColor(235, 235, 235);

    private ProgressBetweenDatesExporter() {
    }

    public static void writePdf(HttpServletResponse response, Report report) throws IOException {
        String scope = report.level == Level.STATES ? "All_States"
                : report.level == Level.DISTRICTS ? report.stateName : report.districtName;
        String fileName = ("Progress_" + scope + "_" + report.fromLabel + "_to_" + report.toLabel)
                .replaceAll("[^A-Za-z0-9_\\-]", "_") + ".pdf";
        Document document = new Document(PageSize.A4.rotate(), 20, 20, 20, 20);
        try {
            response.setContentType("application/pdf");
            response.setHeader("Content-Disposition", "attachment; filename=\"" + fileName + "\"");
            PdfWriter.getInstance(document, response.getOutputStream());
            document.open();
            PdfExporter.addHeaderToPdf(document);

            Paragraph title = new Paragraph(report.title, TITLE_FONT);
            title.setAlignment(Element.ALIGN_CENTER);
            document.add(title);
            Paragraph scopeLine = new Paragraph(report.scope, SUB_FONT);
            scopeLine.setAlignment(Element.ALIGN_CENTER);
            scopeLine.setSpacingAfter(6f);
            document.add(scopeLine);

            if (report.level == Level.DISTRICT) {
                document.add(singleDistrictTable(report));
            } else {
                for (ComponentTable table : report.tables) {
                    Paragraph section = new Paragraph(table.title, SECTION_FONT);
                    section.setSpacingBefore(8f);
                    section.setSpacingAfter(4f);
                    document.add(section);
                    document.add(listTable(report, table));
                }
            }

            Paragraph note = new Paragraph(report.note, DATA_FONT);
            note.setSpacingBefore(10f);
            document.add(note);
            if (report.missingNote != null) {
                document.add(new Paragraph(report.missingNote, DOWN_FONT));
            }
        } catch (Exception e) {
            throw new IOException("Could not create progress between dates PDF", e);
        } finally {
            document.close();
        }
    }

    private static PdfPTable listTable(Report report, ComponentTable table) {
        int n = table.indicators.size();
        float[] widths = new float[2 + n * 3];
        widths[0] = 3f;
        widths[1] = 12f;
        for (int i = 2; i < widths.length; i++) {
            widths[i] = 85f / (n * 3);
        }
        PdfPTable pdf = new PdfPTable(widths);
        pdf.setWidthPercentage(100f);
        pdf.setHeaderRows(2);

        PdfPCell sno = header("S. No");
        sno.setRowspan(2);
        pdf.addCell(sno);
        PdfPCell name = header(report.level == Level.STATES ? "State / UT" : "District");
        name.setRowspan(2);
        pdf.addCell(name);
        for (int i = 0; i < n; i++) {
            PdfPCell ind = header(table.indicators.get(i).label);
            ind.setColspan(3);
            pdf.addCell(ind);
        }
        for (int i = 0; i < n; i++) {
            pdf.addCell(header("As on\n" + report.fromLabel));
            pdf.addCell(header("As on\n" + report.toLabel));
            pdf.addCell(header("Progress"));
        }

        for (Row row : table.rows) {
            addRow(pdf, row, DATA_FONT, null);
        }
        addRow(pdf, table.total, TOTAL_FONT, TOTAL_BG);
        return pdf;
    }

    private static void addRow(PdfPTable pdf, Row row, Font font, BaseColor bg) {
        pdf.addCell(cell(row.sno, font, Element.ALIGN_CENTER, bg));
        pdf.addCell(cell(row.getDisplayName(), font, Element.ALIGN_LEFT, bg));
        for (Cell c : row.cells) {
            pdf.addCell(cell(c.from, font, Element.ALIGN_RIGHT, bg));
            pdf.addCell(cell(c.to, font, Element.ALIGN_RIGHT, bg));
            pdf.addCell(cell(c.progress, progressFont(c), Element.ALIGN_RIGHT, bg));
        }
    }

    private static PdfPTable singleDistrictTable(Report report) {
        PdfPTable pdf = new PdfPTable(new float[]{5f, 28f, 30f, 12f, 12f, 12f});
        pdf.setWidthPercentage(100f);
        pdf.setHeaderRows(1);
        pdf.addCell(header("S. No"));
        pdf.addCell(header("Component"));
        pdf.addCell(header("Indicator"));
        pdf.addCell(header("As on " + report.fromLabel));
        pdf.addCell(header("As on " + report.toLabel));
        pdf.addCell(header("Progress"));
        int sno = 1;
        for (ComponentTable table : report.tables) {
            Row row = table.rows.isEmpty() ? table.total : table.rows.get(0);
            int n = table.indicators.size();
            for (int i = 0; i < n; i++) {
                Cell c = row.cells.get(i);
                pdf.addCell(cell(String.valueOf(sno++), DATA_FONT, Element.ALIGN_CENTER, null));
                if (i == 0) {
                    PdfPCell comp = cell(table.title, TOTAL_FONT, Element.ALIGN_LEFT, null);
                    comp.setRowspan(n);
                    pdf.addCell(comp);
                }
                pdf.addCell(cell(table.indicators.get(i).label, DATA_FONT, Element.ALIGN_LEFT, null));
                pdf.addCell(cell(c.from, DATA_FONT, Element.ALIGN_RIGHT, null));
                pdf.addCell(cell(c.to, DATA_FONT, Element.ALIGN_RIGHT, null));
                pdf.addCell(cell(c.progress, progressFont(c), Element.ALIGN_RIGHT, null));
            }
        }
        return pdf;
    }

    private static Font progressFont(Cell c) {
        return c.sign > 0 ? UP_FONT : c.sign < 0 ? DOWN_FONT : DATA_FONT;
    }

    private static PdfPCell header(String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text, HEADER_FONT));
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(HEADER_BG);
        cell.setPadding(3f);
        return cell;
    }

    private static PdfPCell cell(String text, Font font, int align, BaseColor bg) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "" : text, font));
        cell.setHorizontalAlignment(align);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(2.5f);
        if (bg != null) {
            cell.setBackgroundColor(bg);
        }
        return cell;
    }
}
