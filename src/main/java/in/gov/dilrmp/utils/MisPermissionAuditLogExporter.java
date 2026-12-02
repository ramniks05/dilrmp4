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
import in.gov.dilrmp.models.dataEntryModel.MisPermissionAuditLog;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.DefaultIndexedColorMap;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.IOException;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class MisPermissionAuditLogExporter {

    private static final String[] HEADERS = {
            "S.No.",
            "State Name",
            "District Name",
            "Username",
            "Permission Type",
            "Previous Permission Status",
            "New Permission Status",
            "Action",
            "Modified By",
            "Modified Date & Time"
    };

    private static final int LAST_COLUMN = HEADERS.length - 1;
    private static final BaseColor HEADER_COLOR = new BaseColor(23, 162, 184);
    private static final Font TITLE_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 14, Font.BOLD);
    private static final Font SUB_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 10, Font.BOLD);
    private static final Font HEADER_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 9, Font.BOLD, BaseColor.WHITE);
    private static final Font DATA_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 9, Font.NORMAL);
    private static final DateTimeFormatter GENERATED_ON =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm");

    private MisPermissionAuditLogExporter() {
    }

    public static void writeExcel(HttpServletResponse response, List<MisPermissionAuditLog> rows) throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=\"MIS_Entry_Permission_History_Audit_Log.xlsx\"");

        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            XSSFSheet sheet = workbook.createSheet("MIS Entry Permission History");
            XSSFCellStyle titleStyle = textStyle(workbook, true, 14, HorizontalAlignment.CENTER, false);
            XSSFCellStyle subStyle = textStyle(workbook, true, 11, HorizontalAlignment.CENTER, false);
            XSSFCellStyle datedStyle = textStyle(workbook, false, 10, HorizontalAlignment.RIGHT, false);
            XSSFCellStyle headerStyle = headerStyle(workbook);
            XSSFCellStyle centerStyle = dataStyle(workbook, HorizontalAlignment.CENTER);
            XSSFCellStyle leftStyle = dataStyle(workbook, HorizontalAlignment.LEFT);

            int rowIndex = 0;
            merge(sheet, rowIndex, "Dated : " + generatedOn(), datedStyle);
            rowIndex++;
            merge(sheet, rowIndex, "Department of Land Resources", titleStyle);
            rowIndex++;
            merge(sheet, rowIndex, "Ministry of Rural Development, Government of India", subStyle);
            rowIndex++;
            merge(sheet, rowIndex, "Digital India Land Records Modernization Programme (DILRMP)", subStyle);
            rowIndex++;
            rowIndex++;
            merge(sheet, rowIndex, "MIS Entry Permission History / Audit Log", titleStyle);
            rowIndex++;
            merge(sheet, rowIndex, "Generated on: " + generatedOn(), subStyle);
            rowIndex++;
            rowIndex++;

            XSSFRow header = sheet.createRow(rowIndex++);
            header.setHeightInPoints(32f);
            for (int i = 0; i < HEADERS.length; i++) {
                XSSFCell cell = header.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }

            if (rows == null || rows.isEmpty()) {
                XSSFRow empty = sheet.createRow(rowIndex);
                XSSFCell cell = empty.createCell(0);
                cell.setCellValue("No permission history found for the selected filters.");
                cell.setCellStyle(centerStyle);
                sheet.addMergedRegion(new CellRangeAddress(rowIndex, rowIndex, 0, LAST_COLUMN));
                for (int i = 1; i <= LAST_COLUMN; i++) {
                    empty.createCell(i).setCellStyle(centerStyle);
                }
            } else {
                int serial = 1;
                for (MisPermissionAuditLog log : rows) {
                    XSSFRow row = sheet.createRow(rowIndex++);
                    String[] values = values(serial++, log);
                    for (int i = 0; i < values.length; i++) {
                        XSSFCell cell = row.createCell(i);
                        cell.setCellValue(values[i]);
                        cell.setCellStyle(i == 0 || i == 7 || i == 9 ? centerStyle : leftStyle);
                    }
                }
            }

            int[] widths = {2500, 5500, 5500, 5000, 7000, 7000, 7000, 3500, 5000, 5500};
            for (int i = 0; i < widths.length; i++) {
                sheet.setColumnWidth(i, widths[i]);
            }
            workbook.write(response.getOutputStream());
        }
    }

    public static void writePdf(HttpServletResponse response, List<MisPermissionAuditLog> rows) throws IOException {
        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition", "attachment; filename=\"MIS_Entry_Permission_History_Audit_Log.pdf\"");
        Document document = new Document(PageSize.A4.rotate(), 24, 24, 24, 24);
        try {
            PdfWriter.getInstance(document, response.getOutputStream());
            document.open();
            PdfExporter.addHeaderToPdf(document);

            Paragraph title = new Paragraph("MIS Entry Permission History / Audit Log", TITLE_FONT);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingBefore(8f);
            document.add(title);

            Paragraph meta = new Paragraph("Generated on: " + generatedOn(), SUB_FONT);
            meta.setAlignment(Element.ALIGN_CENTER);
            meta.setSpacingBefore(4f);
            meta.setSpacingAfter(10f);
            document.add(meta);

            PdfPTable table = new PdfPTable(new float[]{7f, 16f, 16f, 14f, 18f, 16f, 16f, 10f, 14f, 16f});
            table.setWidthPercentage(100f);
            table.setHeaderRows(1);
            for (String header : HEADERS) {
                header(table, header);
            }

            if (rows == null || rows.isEmpty()) {
                PdfPCell empty = new PdfPCell(new Phrase("No permission history found for the selected filters.", DATA_FONT));
                empty.setColspan(HEADERS.length);
                empty.setHorizontalAlignment(Element.ALIGN_CENTER);
                empty.setVerticalAlignment(Element.ALIGN_MIDDLE);
                empty.setPadding(8f);
                table.addCell(empty);
            } else {
                int serial = 1;
                for (MisPermissionAuditLog log : rows) {
                    String[] values = values(serial++, log);
                    cell(table, values[0], Element.ALIGN_CENTER);
                    cell(table, values[1], Element.ALIGN_LEFT);
                    cell(table, values[2], Element.ALIGN_LEFT);
                    cell(table, values[3], Element.ALIGN_LEFT);
                    cell(table, values[4], Element.ALIGN_LEFT);
                    cell(table, values[5], Element.ALIGN_LEFT);
                    cell(table, values[6], Element.ALIGN_LEFT);
                    cell(table, values[7], Element.ALIGN_CENTER);
                    cell(table, values[8], Element.ALIGN_LEFT);
                    cell(table, values[9], Element.ALIGN_CENTER);
                }
            }
            document.add(table);
        } catch (Exception e) {
            throw new IOException("Could not create the permission audit log PDF", e);
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
    }

    private static void header(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text, HEADER_FONT));
        cell.setBackgroundColor(HEADER_COLOR);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(6f);
        table.addCell(cell);
    }

    private static void cell(PdfPTable table, String text, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "-" : text, DATA_FONT));
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(4f);
        table.addCell(cell);
    }

    private static void merge(XSSFSheet sheet, int rowIndex, String value, XSSFCellStyle style) {
        XSSFRow row = sheet.createRow(rowIndex);
        XSSFCell cell = row.createCell(0);
        cell.setCellValue(value);
        cell.setCellStyle(style);
        sheet.addMergedRegion(new CellRangeAddress(rowIndex, rowIndex, 0, LAST_COLUMN));
    }

    private static XSSFCellStyle textStyle(XSSFWorkbook workbook,
                                           boolean bold,
                                           int size,
                                           HorizontalAlignment alignment,
                                           boolean fill) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setBold(bold);
        font.setFontHeightInPoints((short) size);
        font.setFontName("Times New Roman");
        style.setFont(font);
        style.setAlignment(alignment);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        if (fill) {
            style.setFillForegroundColor(teal());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }
        return style;
    }

    private static XSSFCellStyle headerStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = textStyle(workbook, true, 10, HorizontalAlignment.CENTER, true);
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 10);
        font.setFontName("Times New Roman");
        font.setColor(new XSSFColor(new byte[]{(byte) 255, (byte) 255, (byte) 255}, new DefaultIndexedColorMap()));
        style.setFont(font);
        style.setWrapText(true);
        applyBorder(style);
        return style;
    }

    private static XSSFCellStyle dataStyle(XSSFWorkbook workbook, HorizontalAlignment alignment) {
        XSSFCellStyle style = textStyle(workbook, false, 10, alignment, false);
        style.setWrapText(true);
        applyBorder(style);
        return style;
    }

    private static void applyBorder(XSSFCellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }

    private static XSSFColor teal() {
        return new XSSFColor(new byte[]{(byte) 23, (byte) 162, (byte) 184}, new DefaultIndexedColorMap());
    }

    private static String generatedOn() {
        return ZonedDateTime.now(ZoneId.of("Asia/Kolkata")).format(GENERATED_ON);
    }

    private static String[] values(int serial, MisPermissionAuditLog log) {
        return new String[]{
                String.valueOf(serial),
                text(log.getStateName()),
                log.getDistrictNameDisplay().equals("—") ? "-" : log.getDistrictNameDisplay(),
                log.getUsernameDisplay().equals("—") ? "-" : log.getUsernameDisplay(),
                text(log.getPermissionType()),
                text(log.getPreviousStatus()),
                text(log.getNewStatus()),
                text(log.getAction()),
                text(log.getModifiedBy()),
                text(log.getModifiedOnDisplay())
        };
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}
