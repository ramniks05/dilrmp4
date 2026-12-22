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
import in.gov.dilrmp.services.finance.FinanceDilrmp2ExpenditureService.FinanceDilrmp2Form;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class FinanceDilrmp2ExpenditurePdfExporter {

    private static final Logger logger = LoggerFactory.getLogger(FinanceDilrmp2ExpenditurePdfExporter.class);
    private static String[] columns(boolean rupeeSign) {
        String unit = rupeeSign ? " (\u20B9)" : " (Rs.)";
        return new String[]{
                ReportLabels.SERIAL_NUMBER,
                "Components",
                "Fund Sanctioned" + unit,
                "Amount Cancelled" + unit,
                "Revised Sanctioned Fund" + unit,
                "Fund Released" + unit,
                "Fund Balance Yet to Be Released" + unit
        };
    }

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
                    reportTitle(form.getTypeName()),
                    "State/UT: " + form.getStateName(),
                    "Unit: Rupees"}) {
                Paragraph paragraph = new Paragraph(heading, HEADING_FONT);
                paragraph.setAlignment(Element.ALIGN_CENTER);
                document.add(paragraph);
            }
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(new float[]{8f, 22f, 13f, 13f, 16f, 20f, 24f});
            table.setWidthPercentage(100f);
            table.setHeaderRows(2);
            Font columnFont = columnHeaderFont();
            boolean rupeeSign = columnFont != HEADER_FONT;
            String[] headers = columns(rupeeSign);
            for (String header : headers) {
                table.addCell(pdfCell(header, columnFont));
            }
            for (int i = 1; i <= headers.length; i++) {
                table.addCell(pdfCell("(" + i + ")", HEADER_FONT));
            }

            BigDecimal sanctionedTotal = BigDecimal.ZERO;
            BigDecimal cancelledTotal = BigDecimal.ZERO;
            BigDecimal revisedTotal = BigDecimal.ZERO;
            BigDecimal releasedTotal = BigDecimal.ZERO;
            BigDecimal balanceTotal = BigDecimal.ZERO;
            for (FinanceDilrmp2Form.Row row : form.getRows()) {
                table.addCell(pdfCell(row.getSerialLabel(), DATA_FONT));
                PdfPCell component = pdfCell(indent(row.getDepth()) + row.getComponentName(), DATA_FONT);
                component.setHorizontalAlignment(Element.ALIGN_LEFT);
                table.addCell(component);
                table.addCell(pdfCell(display(row.getFundSanctioned()), DATA_FONT));
                table.addCell(pdfCell(display(row.getAmountCancelled()), DATA_FONT));
                table.addCell(pdfCell(display(row.getRevisedSanctionedFund()), DATA_FONT));
                String releasedText = releasedAmount(row);
                table.addCell(pdfCell(withPercent(releasedText, row.getRevisedSanctionedFund()), DATA_FONT));
                table.addCell(pdfCell(withPercent(balanceAmount(row), row.getRevisedSanctionedFund()), DATA_FONT));
                sanctionedTotal = sanctionedTotal.add(amount(row.getFundSanctioned()));
                cancelledTotal = cancelledTotal.add(amount(row.getAmountCancelled()));
                revisedTotal = revisedTotal.add(amount(row.getRevisedSanctionedFund()));
                releasedTotal = releasedTotal.add(amount(releasedText));
                balanceTotal = balanceTotal.add(amount(balanceAmount(row)));
            }

            BaseColor totalBg = new BaseColor(255, 244, 230);
            table.addCell(shadedCell("", HEADER_FONT, totalBg, Element.ALIGN_CENTER));
            table.addCell(shadedCell("Total", HEADER_FONT, totalBg, Element.ALIGN_LEFT));
            table.addCell(shadedCell(money(sanctionedTotal), HEADER_FONT, totalBg, Element.ALIGN_CENTER));
            table.addCell(shadedCell(money(cancelledTotal), HEADER_FONT, totalBg, Element.ALIGN_CENTER));
            table.addCell(shadedCell(money(revisedTotal), HEADER_FONT, totalBg, Element.ALIGN_CENTER));
            table.addCell(shadedCell(withPercent(money(releasedTotal), money(revisedTotal)), HEADER_FONT, totalBg, Element.ALIGN_CENTER));
            table.addCell(shadedCell(withPercent(money(balanceTotal), money(revisedTotal)), HEADER_FONT, totalBg, Element.ALIGN_CENTER));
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

    private static Font columnHeaderFont() {
        InputStream input = FinanceDilrmp2ExpenditurePdfExporter.class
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
            logger.warn("Could not load the rupee sign font for the Sanction and Release PDF", e);
            return HEADER_FONT;
        } finally {
            try {
                input.close();
            } catch (IOException ignored) {
                logger.warn("Could not close the rupee sign font");
            }
        }
    }

    private static String reportTitle(String typeName) {
        if (typeName == null || typeName.trim().isEmpty()) {
            return "Sanction and Release";
        }
        return typeName.replace("Finance Expenditure", "Sanction and Release");
    }

    private static String fileName(String stateName) {
        String safe = stateName == null ? "State" : stateName.replaceAll("[^A-Za-z0-9]+", "_");
        if (safe.length() > 40) {
            safe = safe.substring(0, 40);
        }
        return "Sanction_and_Release_" + safe + ".pdf";
    }

    private static String indent(int depth) {
        StringBuilder prefix = new StringBuilder();
        for (int i = 0; i < depth; i++) {
            prefix.append("    ");
        }
        return prefix.toString();
    }

    private static String balanceAmount(FinanceDilrmp2Form.Row row) {
        String balance = row.getFundBalance();
        if (balance == null || balance.trim().isEmpty()) {
            return "0.00";
        }
        return balance.trim();
    }

    private static String releasedAmount(FinanceDilrmp2Form.Row row) {
        String released = row.getInstallmentTotal();
        if (released == null || released.trim().isEmpty()) {
            released = row.getFundReleased();
        }
        if (released == null || released.trim().isEmpty()) {
            return "0.00";
        }
        return released.trim();
    }

    private static String withPercent(String released, String revised) {
        BigDecimal amount = amount(released);
        BigDecimal revisedAmount = amount(revised);
        String text = money(amount);
        if (revisedAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return text;
        }
        BigDecimal percent = amount.multiply(new BigDecimal("100"))
                .divide(revisedAmount, 2, RoundingMode.HALF_UP);
        return text + " (" + trimPercent(percent) + "%)";
    }

    private static String trimPercent(BigDecimal percent) {
        String text = percent.setScale(2, RoundingMode.HALF_UP).toPlainString();
        if (text.endsWith(".00")) {
            return text.substring(0, text.length() - 3);
        }
        if (text.endsWith("0")) {
            return text.substring(0, text.length() - 1);
        }
        return text;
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
