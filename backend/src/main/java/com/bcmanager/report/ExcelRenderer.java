package com.bcmanager.report;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

public final class ExcelRenderer {

    private static final int HEADER_ROW = 3;

    private ExcelRenderer() {
    }

    public static byte[] render(List<TabularReport> reports) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CreationHelper helper = wb.getCreationHelper();
            Font titleFont = wb.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            Font boldFont = wb.createFont();
            boldFont.setBold(true);
            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());

            CellStyle titleStyle = wb.createCellStyle();
            titleStyle.setFont(titleFont);
            CellStyle headerStyle = wb.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            CellStyle textStyle = wb.createCellStyle();
            CellStyle moneyStyle = wb.createCellStyle();
            moneyStyle.setDataFormat(helper.createDataFormat().getFormat("#,##0.00"));
            moneyStyle.setAlignment(HorizontalAlignment.RIGHT);
            CellStyle intStyle = wb.createCellStyle();
            intStyle.setDataFormat(helper.createDataFormat().getFormat("0"));
            intStyle.setAlignment(HorizontalAlignment.RIGHT);
            CellStyle dateStyle = wb.createCellStyle();
            dateStyle.setDataFormat(helper.createDataFormat().getFormat("dd-mmm-yyyy"));
            dateStyle.setAlignment(HorizontalAlignment.LEFT);
            CellStyle totalText = wb.createCellStyle();
            totalText.setFont(boldFont);
            totalText.setBorderTop(BorderStyle.THIN);
            CellStyle totalMoney = wb.createCellStyle();
            totalMoney.cloneStyleFrom(moneyStyle);
            totalMoney.setFont(boldFont);
            totalMoney.setBorderTop(BorderStyle.THIN);

            Set<String> usedNames = new HashSet<>();
            for (TabularReport report : reports) {
                Sheet sheet = wb.createSheet(uniqueName(report.sheetName(), usedNames));
                int[] widths = new int[report.headers().size()];
                Row title = sheet.createRow(0);
                Cell titleCell = title.createCell(0);
                titleCell.setCellValue(report.title());
                titleCell.setCellStyle(titleStyle);
                if (report.subtitle() != null && !report.subtitle().isBlank()) {
                    sheet.createRow(1).createCell(0).setCellValue(report.subtitle());
                }
                Row header = sheet.createRow(HEADER_ROW);
                for (int c = 0; c < report.headers().size(); c++) {
                    Cell cell = header.createCell(c);
                    cell.setCellValue(report.headers().get(c));
                    cell.setCellStyle(headerStyle);
                    widths[c] = report.headers().get(c).length();
                }
                int rowIndex = HEADER_ROW + 1;
                for (List<Object> values : report.rows()) {
                    writeRow(sheet.createRow(rowIndex++), values, widths, textStyle, moneyStyle, intStyle, dateStyle);
                }
                if (report.totals() != null) {
                    writeRow(sheet.createRow(rowIndex), report.totals(), widths, totalText, totalMoney, totalText, totalText);
                }
                for (int c = 0; c < widths.length; c++) {
                    sheet.setColumnWidth(c, Math.min(60, Math.max(8, widths[c] + 3)) * 256);
                }
                sheet.createFreezePane(0, HEADER_ROW + 1);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not build the Excel file.", ex);
        }
    }

    private static void writeRow(Row row, List<Object> values, int[] widths, CellStyle text, CellStyle money,
                                 CellStyle integer, CellStyle date) {
        for (int c = 0; c < values.size() && c < widths.length; c++) {
            Object v = values.get(c);
            Cell cell = row.createCell(c);
            if (v == null) {
                cell.setCellStyle(text);
                continue;
            }
            if (v instanceof BigDecimal b) {
                cell.setCellValue(b.doubleValue());
                cell.setCellStyle(money);
                widths[c] = Math.max(widths[c], b.toPlainString().length() + 3);
            } else if (v instanceof Integer || v instanceof Long) {
                cell.setCellValue(((Number) v).doubleValue());
                cell.setCellStyle(integer);
                widths[c] = Math.max(widths[c], String.valueOf(v).length());
            } else if (v instanceof LocalDate d) {
                cell.setCellValue(d);
                cell.setCellStyle(date);
                widths[c] = Math.max(widths[c], 11);
            } else {
                String s = safeText(String.valueOf(v));
                cell.setCellValue(s);
                cell.setCellStyle(text);
                widths[c] = Math.max(widths[c], s.length());
            }
        }
    }

    /** Text that starts with =, +, - or @ is prefixed so Excel can never run it as a formula. */
    static String safeText(String s) {
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) {
            return "'" + s;
        }
        return s;
    }

    static String uniqueName(String raw, Set<String> used) {
        String base = raw == null ? "Sheet" : raw.replaceAll("[\\\\/?*\\[\\]:]", " ").trim();
        if (base.isEmpty()) {
            base = "Sheet";
        }
        if (base.length() > 31) {
            base = base.substring(0, 31);
        }
        String name = base;
        int n = 2;
        while (!used.add(name.toLowerCase())) {
            String suffix = " (" + n++ + ")";
            name = base.substring(0, Math.min(base.length(), 31 - suffix.length())) + suffix;
        }
        return name;
    }
}
