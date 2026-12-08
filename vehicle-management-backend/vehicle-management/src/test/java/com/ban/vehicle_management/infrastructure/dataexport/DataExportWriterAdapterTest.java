package com.ban.vehicle_management.infrastructure.dataexport;

import com.ban.vehicle_management.application.system.dataexport.model.ExportColumn;
import com.ban.vehicle_management.application.system.dataexport.model.ExportTable;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DataExportWriterAdapterTest {
    final DataExportWriterAdapter writer = new DataExportWriterAdapter();
    final ExportTable table = new ExportTable("Dữ liệu khách hàng", List.of(
            new ExportColumn("code", "Mã khách hàng", "code", "text", null),
            new ExportColumn("amount", "Số tiền", "amount", "number", null)),
            List.of(List.of("0000123", new BigDecimal("12500.50")), List.of("=HYPERLINK(\"bad\")", -4)));
    @Test void realExcelPreservesLeadingZeroesNumbersAndTextInsteadOfFormulas() throws Exception {
        var result = writer.write("customers", "excel", table);
        assertTrue(result.filename().endsWith(".xlsx"));
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(result.bytes()))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals("Mã khách hàng", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("0000123", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals(CellType.STRING, sheet.getRow(2).getCell(0).getCellType());
            assertEquals(12500.5, sheet.getRow(1).getCell(1).getNumericCellValue());
            assertEquals(2, result.rowCount());
        }
    }
    @Test void csvHasBomEscapingAndFormulaProtectionAndPreservesNegativeNumbers() {
        String csv = new String(writer.write("customers", "csv", table).bytes(), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("\uFEFF\"Mã khách hàng\""));
        assertTrue(csv.contains("\"'=HYPERLINK(\"\"bad\"\")\""));
        assertTrue(csv.contains("\"-4\""));
    }
    @Test void pdfContainsVietnameseHeadersAndEveryRow() throws Exception {
        var file = writer.write("customers", "pdf", table);
        assertEquals("%PDF", new String(file.bytes(), 0, 4, StandardCharsets.US_ASCII));
        try (var pdf = Loader.loadPDF(file.bytes())) {
            String text = new PDFTextStripper().getText(pdf);
            assertTrue(text.contains("Dữ liệu khách hàng"));
            assertTrue(text.contains("Mã khách hàng"));
            assertTrue(text.contains("0000123"));
            assertTrue(text.contains("12500.50"));
        }
    }
    @Test void pdfPaginatesLongWideTablesWithoutDroppingLastRowsOrColumns() throws Exception {
        var columns = java.util.stream.IntStream.range(0, 10).mapToObj(i -> new ExportColumn("c" + i, "Cột " + i, "c" + i, "text", null)).toList();
        var rows = java.util.stream.IntStream.range(0, 80).mapToObj(i -> java.util.stream.IntStream.range(0, 10).mapToObj(j -> (Object) ("Dòng " + i + "/" + j)).toList()).toList();
        try (var pdf = Loader.loadPDF(writer.write("wide", "pdf", new ExportTable("Báo cáo", columns, rows)).bytes())) {
            String text = new PDFTextStripper().getText(pdf);
            assertTrue(pdf.getNumberOfPages() > 2);
            assertTrue(text.contains("Cột 9"));
            assertTrue(text.contains("Dòng 79/9"));
        }
    }
}
