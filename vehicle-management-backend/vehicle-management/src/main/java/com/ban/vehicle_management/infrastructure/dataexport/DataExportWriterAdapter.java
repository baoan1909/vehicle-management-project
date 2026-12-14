package com.ban.vehicle_management.infrastructure.dataexport;

import com.ban.vehicle_management.application.system.dataexport.model.ExportColumn;
import com.ban.vehicle_management.application.system.dataexport.model.ExportFile;
import com.ban.vehicle_management.application.system.dataexport.model.ExportTable;
import com.ban.vehicle_management.application.system.dataexport.port.out.DataExportWriterPortOut;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.stereotype.Component;

@Component
public class DataExportWriterAdapter implements DataExportWriterPortOut {
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    @Override
    public ExportFile write(String datasetId, String format, ExportTable table) {
        try {
            String filename = datasetId + "-" + TIMESTAMP.withZone(DateTimeUtils.getAppZone()).format(Instant.now());
            return switch (format) {
                case "excel" -> new ExportFile(filename + ".xlsx",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", excel(table), table.rows().size());
                case "csv" -> new ExportFile(filename + ".csv", "text/csv;charset=UTF-8", csv(table), table.rows().size());
                case "pdf" -> new ExportFile(filename + ".pdf", "application/pdf", pdf(table), table.rows().size());
                default -> throw new IllegalArgumentException("Định dạng xuất dữ liệu không hợp lệ");
            };
        } catch (IOException exception) {
            throw new IllegalStateException("Không thể tạo file xuất dữ liệu", exception);
        }
    }

    private byte[] excel(ExportTable table) throws IOException {
        try (var workbook = new SXSSFWorkbook(100); var output = new ByteArrayOutputStream()) {
            workbook.setCompressTempFiles(true);
            var sheet = workbook.createSheet("Dữ liệu");
            var headerStyle = workbook.createCellStyle();
            var font = workbook.createFont();
            font.setBold(true);
            font.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(font);
            headerStyle.setFillForegroundColor(IndexedColors.ROYAL_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            var header = sheet.createRow(0);
            for (int index = 0; index < table.columns().size(); index++) {
                var cell = header.createCell(index, CellType.STRING);
                cell.setCellValue(table.columns().get(index).label());
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(index, 28 * 256);
            }
            int rowIndex = 1;
            for (var values : table.rows()) {
                // A workbook supports at most 1,048,576 rows per sheet; continue without truncation.
                if (rowIndex == 1_048_576) {
                    sheet = workbook.createSheet("Dữ liệu " + workbook.getNumberOfSheets());
                    rowIndex = 0;
                    var repeated = sheet.createRow(rowIndex++);
                    for (int i = 0; i < table.columns().size(); i++) {
                        repeated.createCell(i).setCellValue(table.columns().get(i).label());
                        sheet.setColumnWidth(i, 28 * 256);
                    }
                }
                var row = sheet.createRow(rowIndex++);
                for (int i = 0; i < values.size(); i++) {
                    Object value = values.get(i);
                    ExportColumn column = table.columns().get(i);
                    var cell = row.createCell(i);
                    if ("number".equals(column.type()) && value instanceof Number number) {
                        cell.setCellValue(number.doubleValue());
                    } else {
                        // Explicit text cells preserve identifiers/leading zeroes and cannot execute formulas.
                        cell.setCellValue(display(value));
                    }
                }
            }
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) workbook.getSheetAt(i).createFreezePane(0, 1);
            workbook.write(output);
            return output.toByteArray();
        }
    }

    private byte[] csv(ExportTable table) {
        StringBuilder result = new StringBuilder("\uFEFF");
        result.append(table.columns().stream().map(c -> quote(c.label(), true)).collect(java.util.stream.Collectors.joining(",")))
                .append("\r\n");
        for (var row : table.rows()) {
            for (int i = 0; i < row.size(); i++) {
                if (i > 0) result.append(',');
                result.append(quote(display(row.get(i)), !(row.get(i) instanceof Number)));
            }
            result.append("\r\n");
        }
        return result.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String quote(String text, boolean protectFormula) {
        String trimmed = text.stripLeading();
        if (protectFormula && !trimmed.isEmpty() && "=+-@\t\r\n".indexOf(trimmed.charAt(0)) >= 0) text = "'" + text;
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    private byte[] pdf(ExportTable table) throws IOException {
        try (var document = new PDDocument(); var output = new ByteArrayOutputStream();
             var fontInput = PDType0Font.class.getResourceAsStream("/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")) {
            if (fontInput == null) throw new IOException("Không tìm thấy font Unicode cho PDF");
            var font = PDType0Font.load(document, fontInput);
            // Split very wide tables into column groups, preserving every selected column at a readable size.
            for (int start = 0; start < table.columns().size(); start += 7) {
                int end = Math.min(start + 7, table.columns().size());
                PdfTable page = new PdfTable(document, font, table, start, end);
                try {
                    page.newPage();
                    for (var row : table.rows()) page.row(row.subList(start, end), false);
                } finally { page.close(); }
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private static String display(Object value) {
        if (value == null) return "";
        if (value instanceof Boolean flag) return flag ? "Có" : "Không";
        if (value instanceof List<?> list) return list.stream().map(DataExportWriterAdapter::display)
                .collect(java.util.stream.Collectors.joining("; "));
        return value.toString();
    }

    private static class PdfTable implements AutoCloseable {
        private final PDDocument document;
        private final PDType0Font font;
        private final ExportTable table;
        private final int start;
        private final int end;
        private PDPageContentStream stream;
        private float y;
        private final float width;

        PdfTable(PDDocument document, PDType0Font font, ExportTable table, int start, int end) {
            this.document = document; this.font = font; this.table = table; this.start = start; this.end = end;
            width = (PDRectangle.A4.getHeight() - 64) / (end - start);
        }

        void newPage() throws IOException {
            close();
            var page = new PDPage(new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth()));
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = page.getMediaBox().getHeight() - 35;
            write(table.title() + " • " + table.rows().size() + " bản ghi • Trang " + document.getNumberOfPages(), 32, y, 11);
            y -= 25;
            row(table.columns().subList(start, end).stream().map(c -> (Object) c.label()).toList(), true);
        }

        void row(List<Object> values, boolean header) throws IOException {
            List<List<String>> lines = new ArrayList<>();
            for (Object value : values) lines.add(wrap(display(value), width - 12));
            int lineCount = lines.stream().mapToInt(List::size).max().orElse(1);
            // Long cell contents continue on subsequent pages instead of being cut off.
            int offset = 0;
            while (offset < lineCount) {
                if (y < 65) newPage();
                int fitting = Math.max(1, (int) ((y - 42) / 12) - 1);
                int count = Math.min(lineCount - offset, fitting);
                float height = count * 12 + 12;
                stream.setStrokingColor(0.8f);
                for (int col = 0; col < values.size(); col++) {
                    float x = 32 + col * width;
                    stream.addRect(x, y - height, width, height);
                    stream.stroke();
                    for (int line = offset; line < Math.min(offset + count, lines.get(col).size()); line++) {
                        write(lines.get(col).get(line), x + 6, y - 13 - (line - offset) * 12, 9);
                    }
                }
                y -= height;
                offset += count;
                if (offset < lineCount) newPage();
            }
        }

        List<String> wrap(String text, float maxWidth) throws IOException {
            List<String> lines = new ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (int point : text.codePoints().toArray()) {
                if (point == '\r') continue;
                String next = new String(Character.toChars(point));
                try { font.encode(next); } catch (IllegalArgumentException ignored) { next = "?"; }
                if (point == '\n' || (line.length() > 0 && font.getStringWidth(line + next) * 9 / 1000 > maxWidth)) {
                    lines.add(line.toString()); line.setLength(0);
                    if (point == '\n') continue;
                }
                line.append(next);
            }
            lines.add(line.toString());
            return lines;
        }

        void write(String text, float x, float y, int size) throws IOException {
            stream.beginText(); stream.setFont(font, size); stream.newLineAtOffset(x, y); stream.showText(text); stream.endText();
        }

        @Override public void close() throws IOException {
            if (stream != null) { stream.close(); stream = null; }
        }
    }
}
