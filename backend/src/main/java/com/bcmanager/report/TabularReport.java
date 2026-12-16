package com.bcmanager.report;

import java.util.List;

/**
 * One table of a report. Cells are plain objects (String, Number, LocalDate or null) so the same data
 * renders to both Excel (with real numbers and dates) and PDF.
 */
public record TabularReport(String sheetName, String title, String subtitle, List<String> headers,
                            List<List<Object>> rows, List<Object> totals) {
}
