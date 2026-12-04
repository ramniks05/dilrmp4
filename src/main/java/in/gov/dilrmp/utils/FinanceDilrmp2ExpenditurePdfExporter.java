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
import in.gov.dilrmp.constants.ReportLabels;
import in.gov.dilrmp.services.finance.FinanceDilrmp2ExpenditureService.FinanceDilrmp2Form;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class FinanceDilrmp2ExpenditurePdfExporter {

    private static final Logger logger = LoggerFactory.getLogger(FinanceDilrmp2ExpenditurePdfExporter.class);
    private static final String[] COLUMNS = {
            ReportLabels.SERIAL_NUMBER,
            "Components",
            "Fund Sanctioned",
            "Amount Cancelled",
            "Revised Sanctioned Fund",
            "Fund Released"
    };

    private static final Font HEADING_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 9, Font.BOLD);
    private static final Font HEADER_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 8, Font.BOLD);
    private static final Font DATA_FONT = new Font(Font.FontFamily.TIMES_ROMAN, 8, Font.NORMAL);

    private FinanceDilrmp2ExpenditurePdfExporter() {
    }

    public static void writePdf(HttpServletResponse response, FinanceDilrmp2Form form) throws IOException {
        String fileName = fileName(form.getStateName());
        Document document = new Document(PageSize.A4.rotate());
        try {
            response.setContentType("application/pdf");
            response.setHeader("Content-Disposition", "attachment; filename=" + fileName);
            PdfWriter.getInstance(document, response.getOutputStream());
            document.open();
            PdfExporter.addHeaderToPdf(document);

            for (String heading : new String[]{
                    form.getTypeName(),
                    "State/UT: " + form.getStateName()}) {
                Paragraph paragraph = new Paragraph(heading, HEADING_FONT);
                paragraph.setAlignment(Element.ALIGN_CENTER);
                document.add(paragraph);
            }
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(new float[]{8f, 36f, 16f, 16f, 20f, 16f});
            table.setWidthPercentage(100f);
            table.setHeaderRows(2);
            for (String header : COLUMNS) {
                table.addCell(pdfCell(header, HEADER_FONT));
            }
            for (int i = 1; i <= COLUMNS.length; i++) {
                table.addCell(pdfCell("(" + i + ")", HEADER_FONT));
            }

            BigDecimal sanctionedTotal = BigDecimal.ZERO;
            BigDecimal cancelledTotal = BigDecimal.ZERO;
            BigDecimal revisedTotal = BigDecimal.ZERO;
            BigDecimal releasedTotal = BigDecimal.ZERO;
            for (FinanceDilrmp2Form.Row row : form.getRows()) {
                table.addCell(pdfCell(row.getSerialLabel(), DATA_FONT));
                PdfPCell component = pdfCell(indent(row.getDepth()) + row.getComponentName(), DATA_FONT);
                component.setHorizontalAlignment(Element.ALIGN_LEFT);
                table.addCell(component);
                table.addCell(pdfCell(display(row.getFundSanctioned()), DATA_FONT));
                table.addCell(pdfCell(display(row.getAmountCancelled()), DATA_FONT));
                table.addCell(pdfCell(display(row.getRevisedSanctionedFund()), DATA_FONT));
                table.addCell(pdfCell(display(row.getFundReleased()), DATA_FONT));
                sanctionedTotal = sanctionedTotal.add(amount(row.getFundSanctioned()));
                cancelledTotal = cancelledTotal.add(amount(row.getAmountCancelled()));
                revisedTotal = revisedTotal.add(amount(row.getRevisedSanctionedFund()));
                releasedTotal = releasedTotal.add(amount(row.getFundReleased()));
            }

            BaseColor totalBg = new BaseColor(255, 244, 230);
            table.addCell(shadedCell("", HEADER_FONT, totalBg, Element.ALIGN_CENTER));
            table.addCell(shadedCell("Total", HEADER_FONT, totalBg, Element.ALIGN_LEFT));
            table.addCell(shadedCell(money(sanctionedTotal), HEADER_FONT, totalBg, Element.ALIGN_CENTER));
            table.addCell(shadedCell(money(cancelledTotal), HEADER_FONT, totalBg, Element.ALIGN_CENTER));
            table.addCell(shadedCell(money(revisedTotal), HEADER_FONT, totalBg, Element.ALIGN_CENTER));
            table.addCell(shadedCell(money(releasedTotal), HEADER_FONT, totalBg, Element.ALIGN_CENTER));
            document.add(table);
            PdfExporter.addFotterToPdf(document);
        } catch (Exception e) {
            logger.error("Error generating DILRMP 2.0 finance expenditure PDF", e);
            if (!response.isCommitted()) {
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to generate PDF.");
            }
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
    }

    private static String fileName(String stateName) {
        String safe = stateName == null ? "State" : stateName.replaceAll("[^A-Za-z0-9]+", "_");
        if (safe.length() > 40) {
            safe = safe.substring(0, 40);
        }
        return "Finance_Expenditure_DILRMP_2_0_" + safe + ".pdf";
    }

    private static String indent(int depth) {
        StringBuilder prefix = new StringBuilder();
        for (int i = 0; i < depth; i++) {
            prefix.append("    ");
        }
        return prefix.toString();
    }

    private static String display(String value) {
        if (value == null || value.trim().isEmpty()) {
            return "-";
        }
        return value.trim();
    }

    private static BigDecimal amount(String value) {
        if (value == null || value.trim().isEmpty()) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(value.trim());
    }

    private static String money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static PdfPCell shadedCell(String text, Font font, BaseColor background, int alignment) {
        PdfPCell cell = pdfCell(text, font);
        cell.setBackgroundColor(background);
        cell.setHorizontalAlignment(alignment);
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
