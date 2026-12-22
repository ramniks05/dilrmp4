package in.gov.dilrmp.utils;

import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Document;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.pdf.BaseFont;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;
import in.gov.dilrmp.constants.ReportLabels;
import in.gov.dilrmp.services.survey.SurveySanctionReleaseService.SurveySanctionForm;
import in.gov.dilrmp.services.survey.SurveySanctionReleaseService.SurveySanctionRow;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;

public final class SurveySanctionReleasePdfExporter {

    private static final Logger logger = LoggerFactory.getLogger(SurveySanctionReleasePdfExporter.class);
    private static final Font HEADING_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 11, Font.BOLD);
    private static final Font HEADER_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 8, Font.BOLD);
    private static final Font DATA_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 8, Font.NORMAL);

    private SurveySanctionReleasePdfExporter() {
    }

    public static void writePdf(HttpServletResponse response, SurveySanctionForm form) throws IOException {
        String fileName = fileName(form.getStateName());
        Document document = new Document(PageSize.A4.rotate());
        try {
            response.setContentType("application/pdf");
            response.setHeader("Content-Disposition", "attachment; filename=" + fileName);
            PdfWriter.getInstance(document, response.getOutputStream());
            document.open();
            PdfExporter.addHeaderToPdf(document);

            String[] headings = new String[]{
                    "Sanction and Release (Survey/Resurvey)",
                    "Period: " + form.getPeriod(),
                    "State/UT: " + form.getStateName()
            };
            for (String heading : headings) {
                Paragraph paragraph = new Paragraph(heading, HEADING_FONT);
                paragraph.setAlignment(Element.ALIGN_CENTER);
                document.add(paragraph);
            }
            document.add(new Paragraph(" "));

            Font columnFont = columnHeaderFont();
            boolean rupeeSign = columnFont != HEADER_FONT;
            String amount = rupeeSign ? "Amount (\u20B9)" : "Amount (Rs.)";
            PdfPTable table = new PdfPTable(new float[]{7f, 16f, 12f, 14f, 12f, 16f, 14f, 16f});
            table.setWidthPercentage(100f);
            table.setHeaderRows(3);
            table.addCell(spanCell(ReportLabels.SERIAL_NUMBER, columnFont, 1, 2));
            table.addCell(spanCell("District", columnFont, 1, 2));
            table.addCell(spanCell("Sanctioned", columnFont, 2, 1));
            table.addCell(spanCell("Cancelled", columnFont, 2, 1));
            table.addCell(spanCell("Revised Sanctioned", columnFont, 2, 1));
            table.addCell(pdfCell(amount, columnFont));
            table.addCell(pdfCell("Area (sq. km)", columnFont));
            table.addCell(pdfCell(amount, columnFont));
            table.addCell(pdfCell("Area (sq. km)", columnFont));
            table.addCell(pdfCell(amount, columnFont));
            table.addCell(pdfCell("Area (sq. km)", columnFont));
            for (int number = 1; number <= 8; number++) {
                table.addCell(pdfCell("(" + number + ")", columnFont));
            }
            for (SurveySanctionRow row : form.getRows()) {
                table.addCell(pdfCell(String.valueOf(row.getSerialNo()), DATA_FONT));
                PdfPCell district = pdfCell(row.getDistrictName(), DATA_FONT);
                district.setHorizontalAlignment(Element.ALIGN_LEFT);
                table.addCell(district);
                table.addCell(pdfCell(plain(row.getFundSanctioned()), DATA_FONT));
                table.addCell(pdfCell(plain(row.getAreaSqKm()), DATA_FONT));
                table.addCell(pdfCell(plain(row.getAmountCancelled()), DATA_FONT));
                table.addCell(pdfCell(plain(row.getAreaCancelled()), DATA_FONT));
                table.addCell(pdfCell(plain(row.getRevisedSanctionedFund()), DATA_FONT));
                table.addCell(pdfCell(plain(row.getRevisedAreaSqKm()), DATA_FONT));
            }
            BaseColor totalBg = new BaseColor(238, 243, 248);
            table.addCell(shadedCell("", HEADER_FONT, totalBg));
            PdfPCell total = shadedCell("Total (" + form.getDistrictCount() + ")", HEADER_FONT, totalBg);
            total.setHorizontalAlignment(Element.ALIGN_LEFT);
            table.addCell(total);
            table.addCell(shadedCell(plain(form.getTotalFundSanctioned()), HEADER_FONT, totalBg));
            table.addCell(shadedCell(plain(form.getTotalAreaSqKm()), HEADER_FONT, totalBg));
            table.addCell(shadedCell(plain(form.getTotalAmountCancelled()), HEADER_FONT, totalBg));
            table.addCell(shadedCell(plain(form.getTotalAreaCancelled()), HEADER_FONT, totalBg));
            table.addCell(shadedCell(plain(form.getTotalRevisedSanctionedFund()), HEADER_FONT, totalBg));
            table.addCell(shadedCell(plain(form.getTotalRevisedAreaSqKm()), HEADER_FONT, totalBg));
            document.add(table);
            PdfExporter.addFotterToPdf(document);
        } catch (Exception e) {
            logger.error("Error generating Survey/Resurvey sanction PDF", e);
            if (!response.isCommitted()) {
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to generate PDF.");
            }
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
    }

    private static Font columnHeaderFont() {
        InputStream input = SurveySanctionReleasePdfExporter.class
                .getResourceAsStream("/static/ux4g/3.3.2/assets/fonts/NotoSans.ttf");
        if (input == null) {
            return HEADER_FONT;
        }
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int read;
            while ((read = input.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            BaseFont base = BaseFont.createFont("NotoSans.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED,
                    false, buffer.toByteArray(), null);
            return new Font(base, 8, Font.BOLD);
        } catch (Exception e) {
            logger.warn("Could not load the rupee sign font for the Survey/Resurvey PDF", e);
            return HEADER_FONT;
        } finally {
            try {
                input.close();
            } catch (IOException ignored) {
                logger.warn("Could not close the rupee sign font");
            }
        }
    }

    private static String fileName(String stateName) {
        String safe = stateName == null ? "State" : stateName.replaceAll("[^A-Za-z0-9]+", "_");
        if (safe.length() > 40) {
            safe = safe.substring(0, 40);
        }
        return "Sanction_and_Release_Survey_Resurvey_" + safe + ".pdf";
    }

    private static String plain(BigDecimal value) {
        return value == null ? "0.00" : value.toPlainString();
    }

    private static PdfPCell shadedCell(String text, Font font, BaseColor background) {
        PdfPCell cell = pdfCell(text, font);
        cell.setBackgroundColor(background);
        return cell;
    }

    private static PdfPCell spanCell(String text, Font font, int colspan, int rowspan) {
        PdfPCell cell = pdfCell(text, font);
        if (colspan > 1) {
            cell.setColspan(colspan);
        }
        if (rowspan > 1) {
            cell.setRowspan(rowspan);
        }
        return cell;
    }

    private static PdfPCell pdfCell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "" : text, font));
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(BaseColor.WHITE);
        return cell;
    }
}
