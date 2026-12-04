package in.gov.dilrmp.services.adminService;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MasterComponentFileValidator {

    private static final int MAX_COMPONENT_LENGTH = 500;
    private static final Pattern GROUP = Pattern.compile("\\(([^)]+)\\)");

    private MasterComponentFileValidator() {
    }

    public static List<FileRow> read(byte[] bytes, String extension) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("The Excel or Word file is empty.");
        }
        try {
            List<FileRow> rows = null;
            if ("xls".equals(extension) || "xlsx".equals(extension)) {
                rows = readExcel(bytes);
            } else if ("docx".equals(extension)) {
                rows = readDocx(bytes);
            } else if ("doc".equals(extension)) {
                throw new IllegalArgumentException("Save the Word file as .docx. S. No. and Component are validated in .docx files.");
            }
            if (rows == null) {
                throw new IllegalArgumentException("Upload an Excel or Word file (.xls, .xlsx, .docx).");
            }
            if (rows.isEmpty()) {
                throw new IllegalArgumentException("The file must contain at least one S. No. and Component row.");
            }
            return rows;
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("The file could not be read. Use a table with S. No. and Component columns.");
        }
    }

    private static List<FileRow> readExcel(byte[] bytes) throws IOException {
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            DataFormatter formatter = new DataFormatter();
            if (workbook.getNumberOfSheets() == 0) {
                throw new IllegalArgumentException("The Excel file must contain S. No. and Component columns.");
            }
            for (int sheetIndex = 0; sheetIndex < workbook.getNumberOfSheets(); sheetIndex++) {
                Sheet sheet = workbook.getSheetAt(sheetIndex);
                List<FileRow> rows = sheet == null ? null : readGrid(sheet, formatter);
                if (rows != null) {
                    return rows;
                }
            }
        }
        throw new IllegalArgumentException("The Excel file must contain S. No. and Component columns.");
    }

    private static List<FileRow> readGrid(Sheet sheet, DataFormatter formatter) {
        int lastRow = Math.min(sheet.getLastRowNum(), sheet.getFirstRowNum() + 30);
        for (int rowIndex = sheet.getFirstRowNum(); rowIndex <= lastRow; rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (row == null) {
                continue;
            }
            int serialColumn = -1;
            int componentColumn = -1;
            short lastCell = row.getLastCellNum();
            for (int cellIndex = 0; cellIndex < lastCell; cellIndex++) {
                String heading = headingKey(formatter.formatCellValue(row.getCell(cellIndex)));
                if (serialColumn < 0 && isSerialHeading(heading)) {
                    serialColumn = cellIndex;
                } else if (componentColumn < 0 && isComponentHeading(heading)) {
                    componentColumn = cellIndex;
                }
            }
            if (serialColumn >= 0 && componentColumn >= 0) {
                return readDataRows(sheet, formatter, rowIndex, serialColumn, componentColumn);
            }
        }
        return null;
    }

    private static List<FileRow> readDataRows(Sheet sheet, DataFormatter formatter, int headerRow, int serialColumn, int componentColumn) {
        List<FileRow> rows = new java.util.ArrayList<>();
        Set<String> serials = new HashSet<>();
        for (int rowIndex = headerRow + 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            String serial = row == null ? "" : cellText(formatter, row.getCell(serialColumn));
            String component = row == null ? "" : cellText(formatter, row.getCell(componentColumn));
            FileRow accepted = acceptRow(serial, component, rowIndex + 1, serials);
            if (accepted != null) {
                rows.add(accepted);
            }
        }
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("The file must contain at least one S. No. and Component row.");
        }
        return rows;
    }

    private static List<FileRow> readDocx(byte[] bytes) throws IOException {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            for (XWPFTable table : document.getTables()) {
                List<FileRow> rows = readWordRows(docxRows(table));
                if (rows != null) {
                    return rows;
                }
            }
        }
        throw new IllegalArgumentException("The Word file must contain a table with S. No. and Component columns.");
    }

    private static List<String[]> docxRows(XWPFTable table) {
        List<String[]> rows = new java.util.ArrayList<>();
        for (XWPFTableRow row : table.getRows()) {
            List<XWPFTableCell> cells = row.getTableCells();
            String[] values = new String[cells.size()];
            for (int i = 0; i < cells.size(); i++) {
                values[i] = cells.get(i).getText();
            }
            rows.add(values);
        }
        return rows;
    }

    private static List<FileRow> readWordRows(List<String[]> rows) {
        int limit = Math.min(rows.size(), 15);
        for (int rowIndex = 0; rowIndex < limit; rowIndex++) {
            String[] cells = rows.get(rowIndex);
            int serialColumn = -1;
            int componentColumn = -1;
            for (int cellIndex = 0; cellIndex < cells.length; cellIndex++) {
                String heading = headingKey(cells[cellIndex]);
                if (serialColumn < 0 && isSerialHeading(heading)) {
                    serialColumn = cellIndex;
                } else if (componentColumn < 0 && isComponentHeading(heading)) {
                    componentColumn = cellIndex;
                }
            }
            if (serialColumn >= 0 && componentColumn >= 0) {
                List<FileRow> accepted = new java.util.ArrayList<>();
                Set<String> serials = new HashSet<>();
                for (int dataIndex = rowIndex + 1; dataIndex < rows.size(); dataIndex++) {
                    String[] data = rows.get(dataIndex);
                    String serial = data.length > serialColumn ? clean(data[serialColumn]) : "";
                    String component = data.length > componentColumn ? clean(data[componentColumn]) : "";
                    FileRow row = acceptRow(serial, component, dataIndex + 1, serials);
                    if (row != null) {
                        accepted.add(row);
                    }
                }
                if (accepted.isEmpty()) {
                    throw new IllegalArgumentException("The file must contain at least one S. No. and Component row.");
                }
                return accepted;
            }
        }
        return null;
    }

    private static FileRow acceptRow(String serial, String component, int rowNumber, Set<String> serials) {
        if (serial.isEmpty() && component.isEmpty()) {
            return null;
        }
        if (serial.isEmpty() || component.isEmpty()) {
            throw new IllegalArgumentException("Row " + rowNumber + " must have both S. No. and Component.");
        }
        if (!validSerial(serial)) {
            throw new IllegalArgumentException("Row " + rowNumber + " has an invalid S. No. '" + serial
                    + "'. Use a value such as 1, 1(A), or 1(A)(i).");
        }
        if (component.length() > MAX_COMPONENT_LENGTH) {
            throw new IllegalArgumentException("Row " + rowNumber + " Component cannot exceed 500 characters.");
        }
        if (!serials.add(serial.toLowerCase(Locale.ENGLISH))) {
            throw new IllegalArgumentException("S. No. '" + serial + "' is repeated in the file.");
        }
        return new FileRow(serial.replaceAll("\\s+", ""), component);
    }

    public static final class FileRow {
        private final String serial;
        private final String component;

        public FileRow(String serial, String component) {
            this.serial = serial;
            this.component = component;
        }

        public String getSerial() { return serial; }
        public String getComponent() { return component; }
    }

    private static boolean validSerial(String serial) {
        String value = serial.replaceAll("\\s+", "");
        if (!value.matches("\\d+(?:\\([^)]+\\))*")) {
            return false;
        }
        Matcher matcher = GROUP.matcher(value);
        while (matcher.find()) {
            String token = matcher.group(1);
            if (!token.matches("[A-Za-z]+") && !token.matches("\\d+")) {
                return false;
            }
        }
        return true;
    }

    private static String cellText(DataFormatter formatter, Cell cell) {
        return cell == null ? "" : clean(formatter.formatCellValue(cell));
    }

    private static String clean(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\u0007', ' ').replace('\r', ' ').replace('\n', ' ').trim().replaceAll("\\s+", " ");
    }

    private static String headingKey(String value) {
        return clean(value).toLowerCase(Locale.ENGLISH).replaceAll("[^a-z0-9]", "");
    }

    private static boolean isSerialHeading(String heading) {
        return "sno".equals(heading) || "srno".equals(heading) || "serialno".equals(heading)
                || "serialnumber".equals(heading) || "slno".equals(heading);
    }

    private static boolean isComponentHeading(String heading) {
        return "component".equals(heading) || "components".equals(heading) || "componentname".equals(heading);
    }
}
