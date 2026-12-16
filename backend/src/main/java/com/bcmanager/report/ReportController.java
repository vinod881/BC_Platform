package com.bcmanager.report;

import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.YearMonth;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
@Tag(name = "Reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/groups/{groupId}/register")
    public ResponseEntity<byte[]> register(@PathVariable Long groupId, @RequestParam(defaultValue = "XLSX") ReportFormat format) {
        return send(reportService.register(groupId, format));
    }

    @GetMapping("/groups/{groupId}/members")
    public ResponseEntity<byte[]> members(@PathVariable Long groupId, @RequestParam(defaultValue = "XLSX") ReportFormat format) {
        return send(reportService.members(groupId, format));
    }

    @GetMapping("/groups/{groupId}/winners")
    public ResponseEntity<byte[]> winners(@PathVariable Long groupId, @RequestParam(defaultValue = "PDF") ReportFormat format) {
        return send(reportService.winners(groupId, format));
    }

    @GetMapping("/monthly")
    public ResponseEntity<byte[]> monthly(@RequestParam Long groupId,
                                          @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
                                          @RequestParam(defaultValue = "PDF") ReportFormat format) {
        return send(reportService.monthly(groupId, month, format));
    }

    @GetMapping("/yearly")
    public ResponseEntity<byte[]> yearly(@RequestParam Long groupId, @RequestParam int year,
                                         @RequestParam(defaultValue = "PDF") ReportFormat format) {
        return send(reportService.yearly(groupId, year, format));
    }

    @GetMapping("/members/{memberId}/statement")
    public ResponseEntity<byte[]> statement(@PathVariable Long memberId, @RequestParam(defaultValue = "PDF") ReportFormat format) {
        return send(reportService.memberStatement(memberId, format));
    }

    @GetMapping("/pending")
    public ResponseEntity<byte[]> pending(@RequestParam(required = false) Long groupId,
                                          @RequestParam(defaultValue = "PDF") ReportFormat format) {
        return send(reportService.pending(groupId, format));
    }

    /** An empty workbook with the column headings the member import expects. */
    @GetMapping("/members-template")
    public ResponseEntity<byte[]> template() {
        TabularReport sheet = new TabularReport("Members", "Member import template",
                "Fill one member per row below the headings. Name is required. Phone is 10 digits.",
                List.of("Name", "Phone", "Amount", "Details", "Seat"), List.of(), null);
        byte[] content = ExcelRenderer.render(List.of(sheet));
        return send(new ReportFile("member-import-template.xlsx", ReportFormat.XLSX.contentType(), content));
    }

    private static ResponseEntity<byte[]> send(ReportFile file) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file.filename()).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(file.content());
    }
}
