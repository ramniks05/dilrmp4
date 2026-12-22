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
import in.gov.dilrmp.services.dolr.MisDataEntryStatusService.DecreaseDistrict;
import in.gov.dilrmp.services.dolr.MisDataEntryStatusService.DecreaseRow;
import in.gov.dilrmp.services.dolr.MisDataEntryStatusService.DecreaseState;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class MisDecreasePdfExporter {

    private static final Font TITLE_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 14, Font.BOLD);
    private static final Font SUB_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 10, Font.BOLD);
    private static final Font HEADER_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 8, Font.BOLD, BaseColor.WHITE);
    private static final Font DATA_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 8, Font.NORMAL);
    private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter SHOW_DATE = DateTimeFormatter.ofPattern("MM/dd/yyyy");
    private static final BaseColor HEADER = new BaseColor(1, 44, 111);

    private MisDecreasePdfExporter() {
    }

    public static void write(HttpServletResponse response, DecreaseState selected,
                             LocalDate from, LocalDate to) throws IOException {
        String fileName = "States_UTs_with_a_decrease_" + from.format(FILE_DATE) + "_to_" + to.format(FILE_DATE) + ".pdf";
        Document document = new Document(PageSize.A4.rotate(), 24, 24, 24, 24);
        try {
            response.setContentType("application/pdf");
            response.setHeader("Content-Disposition", "attachment; filename=\"" + fileName + "\"");
            PdfWriter.getInstance(document, response.getOutputStream());
            document.open();
            PdfExporter.addHeaderToPdf(document);

            Paragraph title = new Paragraph("States/UTs with a decrease", TITLE_FONT);
            title.setAlignment(Element.ALIGN_CENTER);
            document.add(title);
            Paragraph range = new Paragraph(
                    "From " + from.format(SHOW_DATE) + " to Today (" + to.format(SHOW_DATE) + ")", SUB_FONT);
            range.setAlignment(Element.ALIGN_CENTER);
            range.setSpacingAfter(10f);
            document.add(range);

            if (selected != null) {
                document.add(sectionGap());
                document.add(new Paragraph(selected.getStateName(), SUB_FONT));
                addQuestionTable(document, "State MIS Data Entry", selected.getStateRows());
                addQuestionTable(document, "IGR MIS Data Entry", selected.getIgrRows());
                for (DecreaseDistrict district : selected.getDistricts()) {
                    addQuestionTable(document, "District MIS Data Entry — " + district.getDistrictName(), district.getRows());
                }
            } else {
                document.add(new Paragraph("Select a State/UT to download its decrease.", DATA_FONT));
            }
        } catch (Exception ex) {
            throw new IOException("Could not create the decrease list PDF", ex);
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
    }

    private static void addQuestionTable(Document document, String heading, List<DecreaseRow> rows) throws Exception {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        document.add(sectionGap());
        document.add(new Paragraph(heading, SUB_FONT));
        PdfPTable table = new PdfPTable(new float[]{18f, 36f, 14f, 14f, 18f});
        table.setWidthPercentage(100f);
        table.setSpacingBefore(4f);
        table.setHeaderRows(1);
        header(table, "Component Name");
        header(table, "Question");
        header(table, "Current Status");
        header(table, "Previous Status");
        header(table, "Last Updated");
        for (DecreaseRow row : rows) {
            cell(table, row.getComponentName(), Element.ALIGN_LEFT);
            cell(table, row.getQuestion(), Element.ALIGN_LEFT);
            cell(table, row.getCurrentStatus(), Element.ALIGN_RIGHT);
            cell(table, row.getPreviousStatus(), Element.ALIGN_RIGHT);
            cell(table, row.getLastUpdated(), Element.ALIGN_CENTER);
        }
        document.add(table);
    }

    private static Paragraph sectionGap() {
        Paragraph gap = new Paragraph(" ");
        gap.setSpacingBefore(8f);
        return gap;
    }

    private static void header(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text, HEADER_FONT));
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(HEADER);
        cell.setPadding(4f);
        table.addCell(cell);
    }

    private static void cell(PdfPTable table, String text, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "" : text, DATA_FONT));
        cell.setHorizontalAlignment(align);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(3f);
        table.addCell(cell);
    }
}
