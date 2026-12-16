package com.bcmanager.office;

import com.bcmanager.office.OfficeDtos.Summary;
import com.bcmanager.office.OfficeDtos.WinnerRow;
import com.bcmanager.report.ExcelRenderer;
import com.bcmanager.report.ReportFormat;
import com.bcmanager.report.TabularReport;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Excel report of the office account: one summary sheet and one sheet of winner payments. */
@RestController
@RequestMapping("/api/office")
@Tag(name = "Office account")
public class OfficeReportController {

    private final OfficeAccountService service;

    public OfficeReportController(OfficeAccountService service) {
        this.service = service;
    }

    @GetMapping("/report")
    public ResponseEntity<byte[]> report(@RequestParam(required = false) Long groupId,
                                         @RequestParam(required = false) Integer year,
                                         @RequestParam(required = false) Integer month) {
        Summary s = service.summary(groupId, year, month);
        List<List<Object>> summaryRows = new ArrayList<>();
        summaryRows.add(Arrays.asList("Total BC groups", s.totalGroups()));
        summaryRows.add(Arrays.asList("Active BC groups", s.activeGroups()));
        summaryRows.add(Arrays.asList("Completed BC groups", s.completedGroups()));
        summaryRows.add(Arrays.asList("Total collected", s.totalCollected()));
        summaryRows.add(Arrays.asList("Total given to winners", s.totalPaidToWinners()));
        summaryRows.add(Arrays.asList("Office saving (collected - paid to winners)", s.officeSaving()));
        summaryRows.add(Arrays.asList("Fines collected", s.totalFines()));
        summaryRows.add(Arrays.asList("Fines pending", s.finePending()));
        summaryRows.add(Arrays.asList("Deposits", s.deposits()));
        summaryRows.add(Arrays.asList("Withdrawals", s.withdrawals()));
        summaryRows.add(Arrays.asList("Expenses", s.expenses()));
        summaryRows.add(Arrays.asList("Current office balance (money in hand)", s.officeBalance()));
        for (OfficeDtos.AdminMoney a : s.byAdmin()) {
            summaryRows.add(Arrays.asList("Cash with " + a.adminName(), a.holding()));
        }
        TabularReport summary = new TabularReport("Summary", "Office account", "All BC groups together",
                List.of("Item", "Value"), summaryRows, null);

        List<List<Object>> rows = new ArrayList<>();
        BigDecimal collected = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        BigDecimal saving = BigDecimal.ZERO;
        for (WinnerRow w : service.winners(groupId, year, month)) {
            rows.add(Arrays.asList(w.monthStart(), w.groupName(), w.seatNo(), w.memberName(), w.collected(),
                    w.amountPaid(), w.saving(), w.paidByName(), w.paidOn(), w.notes()));
            collected = collected.add(w.collected());
            if (w.amountPaid() != null) {
                paid = paid.add(w.amountPaid());
                saving = saving.add(w.saving());
            }
        }
        TabularReport winners = new TabularReport("Winner payments", "Winner payments", "Amount paid is what the admin entered",
                List.of("Month", "BC", "Seat", "Winner", "Collected", "Paid to winner", "Saving", "Paid by", "Paid on", "Notes"),
                rows, Arrays.asList("Total", null, null, null, collected, paid, saving, null, null, null));

        byte[] content = ExcelRenderer.render(List.of(summary, winners));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(ReportFormat.XLSX.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("office-account.xlsx").build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(content);
    }
}
