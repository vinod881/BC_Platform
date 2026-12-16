package com.bcmanager.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class ExcelRendererTest {

    @Test
    void writesRowsAndNeutralisesFormulas() throws Exception {
        TabularReport r = new TabularReport("Test", "Title", "Sub", List.of("Name", "Amount", "Date"),
                List.of(Arrays.asList("=cmd()", new BigDecimal("6500"), LocalDate.of(2026, 11, 5))),
                Arrays.asList("Total", new BigDecimal("6500"), null));
        byte[] bytes = ExcelRenderer.render(List.of(r));
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            var sheet = wb.getSheet("Test");
            assertEquals("Name", sheet.getRow(3).getCell(0).getStringCellValue());
            assertEquals("'=cmd()", sheet.getRow(4).getCell(0).getStringCellValue());
            assertEquals(6500.0, sheet.getRow(4).getCell(1).getNumericCellValue());
            assertEquals("Total", sheet.getRow(5).getCell(0).getStringCellValue());
        }
    }

    @Test
    void sheetNamesAreUniqueAndLegal() {
        var used = new HashSet<String>();
        String a = ExcelRenderer.uniqueName("A/B:C?", used);
        String b = ExcelRenderer.uniqueName("A/B:C?", used);
        assertTrue(!a.equalsIgnoreCase(b));
        assertTrue(ExcelRenderer.uniqueName("x".repeat(50), used).length() <= 31);
    }

    @Test
    void pdfRendersNonEmptyDocument() {
        TabularReport r = new TabularReport("T", "Title", null, List.of("A", "B"),
                List.of(Arrays.asList("x", new BigDecimal("1234567.5"))), null);
        byte[] pdf = PdfRenderer.render("Org", List.of(r));
        assertTrue(pdf.length > 500);
        assertEquals("%PDF", new String(pdf, 0, 4));
    }
}
