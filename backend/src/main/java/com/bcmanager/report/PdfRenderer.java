package com.bcmanager.report;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Draws reports and receipts to PDF with the built-in Helvetica font, so money is written as "Rs". */
public final class PdfRenderer {

    private static final Color DARK = new Color(23, 37, 84);
    private static final Color STRIPE = new Color(241, 245, 249);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private PdfRenderer() {
    }

    public static byte[] render(String organization, List<TabularReport> reports) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        boolean wide = reports.stream().anyMatch(r -> r.headers().size() > 6);
        Document doc = new Document(wide ? PageSize.A4.rotate() : PageSize.A4, 30, 30, 36, 36);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();
            Font orgFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.GRAY);
            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15, DARK);
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.DARK_GRAY);
            Font headFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, Color.WHITE);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, Color.BLACK);
            Font totalFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, Color.BLACK);
            boolean first = true;
            for (TabularReport report : reports) {
                if (!first) {
                    doc.newPage();
                }
                first = false;
                doc.add(new Paragraph(organization, orgFont));
                doc.add(new Paragraph(report.title(), titleFont));
                if (report.subtitle() != null && !report.subtitle().isBlank()) {
                    Paragraph sub = new Paragraph(report.subtitle(), subFont);
                    sub.setSpacingAfter(8);
                    doc.add(sub);
                }
                doc.add(table(report, headFont, cellFont, totalFont));
            }
            doc.close();
            return out.toByteArray();
        } catch (DocumentException ex) {
            throw new IllegalStateException("Could not build the PDF.", ex);
        }
    }

    private static PdfPTable table(TabularReport report, Font head, Font cell, Font total) throws DocumentException {
        int columns = report.headers().size();
        PdfPTable table = new PdfPTable(columns);
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        for (String h : report.headers()) {
            PdfPCell c = new PdfPCell(new Phrase(h, head));
            c.setBackgroundColor(DARK);
            c.setPadding(4);
            c.setBorder(Rectangle.NO_BORDER);
            table.addCell(c);
        }
        int index = 0;
        for (List<Object> row : report.rows()) {
            addRow(table, row, columns, cell, index++ % 2 == 1 ? STRIPE : null, false);
        }
        if (report.totals() != null) {
            addRow(table, report.totals(), columns, total, null, true);
        }
        return table;
    }

    private static void addRow(PdfPTable table, List<Object> row, int columns, Font font, Color background, boolean topBorder) {
        for (int c = 0; c < columns; c++) {
            Object v = c < row.size() ? row.get(c) : null;
            PdfPCell cell = new PdfPCell(new Phrase(format(v), font));
            cell.setPadding(3.5f);
            cell.setBorder(topBorder ? Rectangle.TOP : Rectangle.NO_BORDER);
            if (background != null) {
                cell.setBackgroundColor(background);
            }
            if (v instanceof Number) {
                cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            }
            table.addCell(cell);
        }
    }

    static String format(Object v) {
        if (v == null) {
            return "";
        }
        if (v instanceof BigDecimal b) {
            NumberFormat nf = NumberFormat.getNumberInstance(new Locale("en", "IN"));
            nf.setMinimumFractionDigits(0);
            nf.setMaximumFractionDigits(2);
            return nf.format(b);
        }
        if (v instanceof LocalDate d) {
            return d.format(DAY);
        }
        return String.valueOf(v);
    }

    /** A small A5 receipt for one received payment. */
    public static byte[] receipt(String organization, String receiptNo, String groupName, String memberName,
                                 int seatNo, String month, BigDecimal amount, LocalDate paidDate, String receivedBy) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A5.rotate(), 36, 36, 36, 36);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();
            doc.add(new Paragraph(organization, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, DARK)));
            Paragraph title = new Paragraph("PAYMENT RECEIPT", FontFactory.getFont(FontFactory.HELVETICA, 10, Color.GRAY));
            title.setSpacingAfter(14);
            doc.add(title);
            PdfPTable table = new PdfPTable(new float[]{1.2f, 2.8f});
            table.setWidthPercentage(100);
            Font label = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.GRAY);
            Font value = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.BLACK);
            line(table, "Receipt no", receiptNo, label, value);
            line(table, "BC", groupName, label, value);
            line(table, "Member", "Seat " + seatNo + "  " + memberName, label, value);
            line(table, "For month", month, label, value);
            line(table, "Amount received", "Rs " + format(amount), label, value);
            line(table, "Date received", paidDate.format(DAY), label, value);
            line(table, "Received by", receivedBy == null ? "-" : receivedBy, label, value);
            doc.add(table);
            Paragraph note = new Paragraph("This receipt was generated by the BC management system.",
                    FontFactory.getFont(FontFactory.HELVETICA, 8, Color.GRAY));
            note.setSpacingBefore(18);
            doc.add(note);
            doc.close();
            return out.toByteArray();
        } catch (DocumentException ex) {
            throw new IllegalStateException("Could not build the receipt.", ex);
        }
    }

    private static void line(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell l = new PdfPCell(new Phrase(label, labelFont));
        l.setBorder(Rectangle.BOTTOM);
        l.setBorderColor(STRIPE);
        l.setPadding(6);
        PdfPCell v = new PdfPCell(new Phrase(value, valueFont));
        v.setBorder(Rectangle.BOTTOM);
        v.setBorderColor(STRIPE);
        v.setPadding(6);
        table.addCell(l);
        table.addCell(v);
    }
}
